package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 功能说明：触发 Job 任务执行请求参数
 *
 * <p>基础设施参数（镜像、CPU/内存/GPU、命名空间）在发布时已固定，此处无需传入。
 * 调用方只需关注本次执行的业务输入数据。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "JobTaskRunRequest", description = "触发 Job 任务执行请求")
public class JobTaskRunRequest {

    @Schema(description = """
            业务输入参数，透传给 Job 容器内的脚本（以环境变量或参数文件形式注入）。
            支持字符串、数字、布尔值及嵌套对象（如 fallback 配置）。
            可传的 Key 见详情接口（GET /api/v1/job-tasks/{id}）返回的 paramSchema 字段。
            不传则完全沿用发布时的默认配置，基础设施参数（镜像/CPU/内存/GPU）无需传入。
            示例：{"batchId": "B-001", "dataPath": "/mnt/data/v3", "fallback": {"retryCount": 3}}""")
    private Map<String, Object> input;
}
