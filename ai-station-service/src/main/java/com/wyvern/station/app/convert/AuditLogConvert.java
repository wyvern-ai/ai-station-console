package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.response.AuditLogResponse;
import com.wyvern.station.common.enumeration.AuditOperationEnum;
import com.wyvern.station.common.enumeration.AuditTargetTypeEnum;
import com.wyvern.station.infrastructure.dao.entity.AuditLogEntity;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 功能说明：审计日志对象转换器
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Component
public class AuditLogConvert {

    private static final DateTimeFormatter CREATED_AT_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * 功能说明：将审计日志实体转为响应 VO
     *
     * @param entity 审计日志实体
     * @return AuditLogResponse VO
     */
    public AuditLogResponse toResponse(AuditLogEntity entity) {
        AuditLogResponse resp = new AuditLogResponse();
        resp.setId(entity.getId());
        resp.setOperation(entity.getOperation());
        resp.setOperationDisplayName(AuditOperationEnum.displayNameOf(entity.getOperation()));
        resp.setTargetType(entity.getTargetType());
        resp.setTargetTypeDisplayName(AuditTargetTypeEnum.displayNameOf(entity.getTargetType()));
        resp.setTargetId(entity.getTargetId());
        resp.setTargetName(entity.getTargetName());
        resp.setOperator(entity.getOperator());
        resp.setOperatorIp(entity.getOperatorIp());
        resp.setDetail(entity.getDetail());
        resp.setResult(entity.getResult());
        resp.setErrorMessage(entity.getErrorMessage());
        if (entity.getCreatedAt() != null) {
            resp.setCreatedAt(CREATED_AT_FMT.format(entity.getCreatedAt().toInstant()));
        }
        return resp;
    }
}
