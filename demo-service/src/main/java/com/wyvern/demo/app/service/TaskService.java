package com.wyvern.demo.app.service;

import com.wyvern.demo.adapter.vo.request.TaskCreateRequest;
import com.wyvern.demo.adapter.vo.request.TaskUpdateRequest;
import com.wyvern.demo.adapter.vo.response.TaskResponse;
import com.wyvern.demo.common.response.PageResponse;

/**
 * 功能说明：任务业务服务接口
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
public interface TaskService {

    /**
     * 功能说明：分页查询任务列表
     *
     * @param page   页码（从 1 开始）
     * @param size   每页大小
     * @param status 状态筛选（可为 null）
     * @return 分页结果
     */
    PageResponse<TaskResponse> getPage(int page, int size, String status);

    /**
     * 功能说明：根据 ID 查询任务
     *
     * @param id 任务 ID
     * @return 任务详情
     */
    TaskResponse getById(Long id);

    /**
     * 功能说明：创建任务
     *
     * @param request 创建请求
     * @return 创建后的任务
     */
    TaskResponse create(TaskCreateRequest request);

    /**
     * 功能说明：更新任务（部分更新，null 字段不覆盖）
     *
     * @param id      任务 ID
     * @param request 更新请求
     * @return 更新后的任务
     */
    TaskResponse update(Long id, TaskUpdateRequest request);

    /**
     * 功能说明：删除任务
     *
     * @param id 任务 ID
     */
    void delete(Long id);
}
