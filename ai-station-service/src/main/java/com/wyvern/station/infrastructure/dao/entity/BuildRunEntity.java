package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("build_run")
public class BuildRunEntity extends BaseEntity {

    /**
     * 所属 K8s 集群 id，由 TenantLineInnerInterceptor 自动维护；
     * 避免切换集群后"查日志/取消"等操作误作用到新集群的同名 Kaniko Job
     */
    @TableField("cluster_id")
    private Long clusterId;

    @TableField("pipeline_id")
    private Long pipelineId;

    @TableField("run_number")
    private Integer runNumber;

    @TableField("git_ref_type")
    private String gitRefType;

    @TableField("git_ref_name")
    private String gitRefName;

    @TableField("zip_original_filename")
    private String zipOriginalFilename;

    @TableField("context_download_token")
    private String contextDownloadToken;

    @TableField("image_tag")
    private String imageTag;

    @TableField("full_image_reference")
    private String fullImageReference;

    @TableField("git_commit_sha_short")
    private String gitCommitShaShort;

    @TableField("status")
    private String status;

    @TableField("k8s_job_name")
    private String k8sJobName;

    @TableField("failure_message")
    private String failureMessage;

    @TableField("started_at")
    private Date startedAt;

    @TableField("finished_at")
    private Date finishedAt;
}
