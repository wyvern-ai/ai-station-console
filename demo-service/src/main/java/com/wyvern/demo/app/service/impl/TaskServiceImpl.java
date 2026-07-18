package com.wyvern.demo.app.service.impl;

import com.wyvern.demo.adapter.vo.request.TaskCreateRequest;
import com.wyvern.demo.adapter.vo.request.TaskUpdateRequest;
import com.wyvern.demo.adapter.vo.response.TaskResponse;
import com.wyvern.demo.app.service.TaskService;
import com.wyvern.demo.common.exception.HttpMessageException;
import com.wyvern.demo.common.exception.TaskExceptionEnum;
import com.wyvern.demo.common.response.PageResponse;
import com.wyvern.demo.infrastructure.dao.TaskDaoService;
import com.wyvern.demo.infrastructure.dao.entity.TaskEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 功能说明：任务业务服务实现
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {

    private static final Set<String> VALID_STATUSES = Set.of("PENDING", "IN_PROGRESS", "DONE");

    private final TaskDaoService taskDaoService;

    @Override
    public PageResponse<TaskResponse> getPage(int page, int size, String status) {
        PageHelper.startPage(page, size);
        LambdaQueryWrapper<TaskEntity> wrapper = new LambdaQueryWrapper<TaskEntity>()
                .eq(StringUtils.hasText(status), TaskEntity::getStatus, status)
                .orderByDesc(TaskEntity::getCreatedAt);
        List<TaskEntity> entities = taskDaoService.list(wrapper);
        PageInfo<TaskEntity> pageInfo = new PageInfo<>(entities);
        return PageResponse.from(pageInfo, this::toResponseList);
    }

    @Override
    public TaskResponse getById(Long id) {
        TaskEntity entity = taskDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, TaskExceptionEnum.TASK_NOT_FOUND,
                    "id=" + id);
        }
        return toResponse(entity);
    }

    @Override
    public TaskResponse create(TaskCreateRequest request) {
        if (StringUtils.hasText(request.getStatus())) {
            validateStatus(request.getStatus());
        }
        TaskEntity entity = new TaskEntity();
        entity.setTitle(request.getTitle());
        entity.setDescription(request.getDescription());
        entity.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "PENDING");
        taskDaoService.save(entity);
        log.info("Created task id={}", entity.getId());
        return toResponse(entity);
    }

    @Override
    public TaskResponse update(Long id, TaskUpdateRequest request) {
        TaskEntity entity = taskDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, TaskExceptionEnum.TASK_NOT_FOUND,
                    "id=" + id);
        }
        if (StringUtils.hasText(request.getTitle())) {
            entity.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (StringUtils.hasText(request.getStatus())) {
            validateStatus(request.getStatus());
            entity.setStatus(request.getStatus());
        }
        taskDaoService.updateById(entity);
        log.info("Updated task id={}", id);
        return toResponse(entity);
    }

    @Override
    public void delete(Long id) {
        if (!taskDaoService.removeById(id)) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, TaskExceptionEnum.TASK_NOT_FOUND,
                    "id=" + id);
        }
        log.info("Deleted task id={}", id);
    }

    private void validateStatus(String status) {
        if (!VALID_STATUSES.contains(status)) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, TaskExceptionEnum.TASK_STATUS_INVALID,
                    "allowed: " + VALID_STATUSES);
        }
    }

    private TaskResponse toResponse(TaskEntity entity) {
        TaskResponse resp = new TaskResponse();
        resp.setId(entity.getId());
        resp.setTitle(entity.getTitle());
        resp.setDescription(entity.getDescription());
        resp.setStatus(entity.getStatus());
        resp.setCreatedAt(entity.getCreatedAt());
        resp.setUpdatedAt(entity.getUpdatedAt());
        return resp;
    }

    private List<TaskResponse> toResponseList(List<TaskEntity> entities) {
        return entities.stream().map(this::toResponse).toList();
    }
}
