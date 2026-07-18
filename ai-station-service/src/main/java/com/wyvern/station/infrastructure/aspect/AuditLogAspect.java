package com.wyvern.station.infrastructure.aspect;

import com.wyvern.station.adapter.vo.request.ClusterUpsertRequest;
import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.ClusterResponse;
import com.wyvern.station.app.service.K8sClusterService;
import com.wyvern.station.common.enumeration.AuditOperationEnum;
import com.wyvern.station.common.enumeration.AuditTargetTypeEnum;
import com.wyvern.station.common.utils.UserContext;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import com.wyvern.station.infrastructure.dao.AuditLogDaoService;
import com.wyvern.station.infrastructure.dao.entity.AuditLogEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

/**
 * 功能说明：操作审计日志切面，拦截所有打了 {@link AuditLog} 注解的 Controller 方法。
 *
 * <p>切面执行顺序：
 * <ol>
 *   <li>从 {@link UserContext} 读取当前操作人信息。</li>
 *   <li>从 {@link HttpServletRequest} 读取客户端真实 IP（兼容代理转发）。</li>
 *   <li>从方法参数名中提取目标 ID（参数名 {@code id}）和目标名称（参数名 {@code name} / {@code instanceName} /
 *       或 {@code ClusterUpsertRequest#name}）。</li>
 *   <li>对 {@link AuditTargetTypeEnum#K8S_CLUSTER}：断开/删配置前读取当前活跃集群；激活/重连成功则从响应体
 *       {@link ActiveClusterStatusResponse} 或 {@link ClusterResponse} 取集群名。</li>
 *   <li>对 {@link AuditOperationEnum#SYNC_TEMPLATES} / {@link AuditTargetTypeEnum#APP_TEMPLATE}：写入内置模板同步的对象名称，
 *       成功后再用响应中的 {@code syncedCount} 细化文案。</li>
 *   <li>执行目标方法，捕获异常。</li>
 *   <li>将结果（success / failed）和错误信息写入 {@code audit_log} 表；写入失败时仅打印错误日志，不影响主流程。</li>
 * </ol>
 * </p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private final AuditLogDaoService auditLogDaoService;
    private final K8sClusterService k8sClusterService;

    /**
     * 功能说明：环绕增强，拦截所有被 {@link AuditLog} 标注的方法
     *
     * @param pjp      连接点
     * @param auditLog 注解实例
     * @return 目标方法的返回值
     * @throws Throwable 目标方法抛出的异常（原样重抛，不吞掉）
     */
    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setOperation(auditLog.operation());
        entity.setTargetType(auditLog.targetType());

        fillOperatorInfo(entity);
        fillTargetInfo(entity, pjp);
        captureK8sClusterTargetBeforeDisconnect(entity, auditLog);
        fillSyncTemplatesTargetName(entity, auditLog, pjp);

        Object result;
        try {
            result = pjp.proceed();
            entity.setResult("success");
            enrichK8sClusterTargetFromResponse(entity, auditLog, result);
            enrichSyncTemplatesTargetFromResponse(entity, auditLog, result);
        } catch (Exception e) {
            if (auditLog.recordException()) {
                entity.setResult("failed");
                String msg = e.getMessage();
                entity.setErrorMessage(msg != null && msg.length() > 500 ? msg.substring(0, 500) : msg);
                saveQuietly(entity);
            }
            throw e;
        }

        saveQuietly(entity);
        return result;
    }

    // ──────────────────────────────────────────────────────────────
    // 私有辅助方法
    // ──────────────────────────────────────────────────────────────

    /**
     * 从 {@link UserContext} 获取操作人，从当前 HTTP 请求获取客户端真实 IP。
     *
     * @param entity 待填充的审计日志实体
     */
    private void fillOperatorInfo(AuditLogEntity entity) {
        UserContext.LoginUser user = UserContext.getUser();
        if (user != null) {
            String name = StringUtils.hasText(user.userName()) ? user.userName() : user.userId();
            entity.setOperator(name);
        }
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                entity.setOperatorIp(resolveClientIp(attrs.getRequest()));
            }
        } catch (Exception e) {
            log.debug("[AuditLog] 获取请求 IP 失败: {}", e.getMessage());
        }
    }

    /**
     * 从方法参数中尽力提取目标 ID 与名称：
     * <ul>
     *   <li>参数名 {@code id} / {@code executionId} / {@code runId} / {@code pipelineId}（Long）→ {@code targetId}
     *       （优先级：{@code runId} > {@code executionId} > {@code id} > {@code pipelineId}，
     *       保证嵌套路径 {@code /{pipelineId}/runs/{runId}} 时记录的是真正被操作的子资源 ID）</li>
     *   <li>参数名 {@code name} 或 {@code instanceName}（String）→ {@code targetName}；
     *       若同时存在 {@code namespace} 路径参数，则拼接为 {@code namespace/name}</li>
     *   <li>参数为 {@link ClusterUpsertRequest} 且带 {@code name} → {@code targetName}</li>
     * </ul>
     *
     * @param entity 待填充的审计日志实体
     * @param pjp    连接点，用于读取参数名与参数值
     */
    private void fillTargetInfo(AuditLogEntity entity, ProceedingJoinPoint pjp) {
        try {
            MethodSignature signature = (MethodSignature) pjp.getSignature();
            String[] paramNames = signature.getParameterNames();
            Object[] args = pjp.getArgs();
            if (paramNames == null) {
                return;
            }
            // 先收集可能的 ID / 名称，再按优先级落库
            String idFromId = null;
            String idFromExecution = null;
            String idFromRun = null;
            String idFromPipeline = null;
            String resourceName = null;
            String namespaceName = null;
            for (int i = 0; i < paramNames.length; i++) {
                if (i >= args.length || args[i] == null) {
                    continue;
                }
                String pName = paramNames[i];
                Object pVal  = args[i];
                if ("id".equals(pName) && pVal instanceof Long) {
                    idFromId = pVal.toString();
                } else if ("executionId".equals(pName) && pVal instanceof Long) {
                    idFromExecution = pVal.toString();
                } else if ("runId".equals(pName) && pVal instanceof Long) {
                    idFromRun = pVal.toString();
                } else if ("pipelineId".equals(pName) && pVal instanceof Long) {
                    idFromPipeline = pVal.toString();
                } else if (("name".equals(pName) || "instanceName".equals(pName))
                        && pVal instanceof String s && StringUtils.hasText(s)) {
                    resourceName = s;
                } else if ("namespace".equals(pName) && pVal instanceof String s && StringUtils.hasText(s)) {
                    namespaceName = s;
                } else if ("request".equals(pName) && pVal instanceof ClusterUpsertRequest cur
                        && StringUtils.hasText(cur.getName())) {
                    entity.setTargetName(cur.getName());
                }
            }
            if (idFromRun != null) {
                entity.setTargetId(idFromRun);
            } else if (idFromExecution != null) {
                entity.setTargetId(idFromExecution);
            } else if (idFromId != null) {
                entity.setTargetId(idFromId);
            } else if (idFromPipeline != null) {
                entity.setTargetId(idFromPipeline);
            }
            if (StringUtils.hasText(resourceName) && !StringUtils.hasText(entity.getTargetName())) {
                entity.setTargetName(StringUtils.hasText(namespaceName)
                        ? namespaceName + "/" + resourceName
                        : resourceName);
            }
        } catch (Exception e) {
            log.debug("[AuditLog] 提取目标信息失败: {}", e.getMessage());
        }
    }

    /**
     * 断开/删除集群前记录当前活跃集群名（方法执行后活跃集群可能已消失）。
     */
    private void captureK8sClusterTargetBeforeDisconnect(AuditLogEntity entity, AuditLog auditLog) {
        if (!AuditTargetTypeEnum.K8S_CLUSTER.getCode().equals(auditLog.targetType())
                || StringUtils.hasText(entity.getTargetName())) {
            return;
        }
        String op = auditLog.operation();
        if (!AuditOperationEnum.DISCONNECT.getCode().equals(op)
                && !AuditOperationEnum.DELETE.getCode().equals(op)) {
            return;
        }
        try {
            ActiveClusterStatusResponse st = k8sClusterService.getActiveStatus();
            if (StringUtils.hasText(st.getActiveClusterName())) {
                entity.setTargetName(st.getActiveClusterName());
                return;
            }
        } catch (Exception e) {
            log.debug("[AuditLog] 读取活跃集群状态失败: {}", e.getMessage());
        }
        entity.setTargetName("K3s 集群");
    }

    /**
     * 激活/重连成功后从响应体写入集群名，便于审计查询。
     */
    private void enrichK8sClusterTargetFromResponse(AuditLogEntity entity, AuditLog auditLog, Object result) {
        if (!AuditTargetTypeEnum.K8S_CLUSTER.getCode().equals(auditLog.targetType())
                || StringUtils.hasText(entity.getTargetName())) {
            return;
        }
        if (result instanceof ResponseEntity<?> re) {
            Object body = re.getBody();
            if (body instanceof ActiveClusterStatusResponse st && StringUtils.hasText(st.getActiveClusterName())) {
                entity.setTargetName(st.getActiveClusterName());
                return;
            }
            if (body instanceof ClusterResponse cr && StringUtils.hasText(cr.getName())) {
                entity.setTargetName(cr.getName());
                return;
            }
        }
        entity.setTargetName("K3s 集群");
    }

    /**
     * 内置模板同步无具体模板 key 参数：根据是否强制覆盖写入可读对象名称。
     */
    private void fillSyncTemplatesTargetName(AuditLogEntity entity, AuditLog auditLog, ProceedingJoinPoint pjp) {
        if (!AuditOperationEnum.SYNC_TEMPLATES.getCode().equals(auditLog.operation())
                || !AuditTargetTypeEnum.APP_TEMPLATE.getCode().equals(auditLog.targetType())
                || StringUtils.hasText(entity.getTargetName())) {
            return;
        }
        boolean force = readBooleanRequestParam(pjp, "force");
        entity.setTargetName(force ? "classpath 内置模板（强制覆盖）" : "classpath 内置应用模板");
    }

    /**
     * 同步成功后用 {@code syncedCount} 更新对象名称，便于区分批次。
     */
    private void enrichSyncTemplatesTargetFromResponse(AuditLogEntity entity, AuditLog auditLog, Object result) {
        if (!AuditOperationEnum.SYNC_TEMPLATES.getCode().equals(auditLog.operation())
                || !AuditTargetTypeEnum.APP_TEMPLATE.getCode().equals(auditLog.targetType())) {
            return;
        }
        if (!(result instanceof ResponseEntity<?> re) || re.getBody() == null) {
            return;
        }
        Object body = re.getBody();
        if (!(body instanceof Map<?, ?> map)) {
            return;
        }
        Object n = map.get("syncedCount");
        if (n instanceof Number num) {
            entity.setTargetName(String.format("内置应用模板 · 本次处理 %d 个", num.intValue()));
        }
    }

    private static boolean readBooleanRequestParam(ProceedingJoinPoint pjp, String paramName) {
        try {
            MethodSignature signature = (MethodSignature) pjp.getSignature();
            String[] paramNames = signature.getParameterNames();
            Object[] args = pjp.getArgs();
            if (paramNames == null || args == null) {
                return false;
            }
            for (int i = 0; i < paramNames.length && i < args.length; i++) {
                if (paramName.equals(paramNames[i]) && args[i] instanceof Boolean b) {
                    return b;
                }
            }
        } catch (Exception e) {
            // 忽略，返回默认值 false
        }
        return false;
    }

    /**
     * 解析客户端真实 IP，兼容 Nginx / 网关的 {@code X-Forwarded-For} 和 {@code X-Real-IP} 转发头。
     *
     * @param request 当前 HTTP 请求
     * @return 客户端 IP 地址
     */
    private String resolveClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (!StringUtils.hasText(ip) || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (!StringUtils.hasText(ip) || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // X-Forwarded-For 可能包含多个 IP（逗号分隔），取最左边一个（最原始的客户端）
        if (StringUtils.hasText(ip) && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 安全写入审计日志：写入失败时仅打印错误日志，不影响主业务流程。
     *
     * @param entity 待写入的审计日志实体
     */
    private void saveQuietly(AuditLogEntity entity) {
        try {
            auditLogDaoService.insert(entity);
        } catch (Exception e) {
            log.error("[AuditLog] 写入审计日志失败: operation={}, targetType={}",
                    entity.getOperation(), entity.getTargetType(), e);
        }
    }
}
