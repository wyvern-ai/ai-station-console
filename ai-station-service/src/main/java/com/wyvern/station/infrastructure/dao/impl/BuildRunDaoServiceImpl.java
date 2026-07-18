package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.BuildRunDaoService;
import com.wyvern.station.infrastructure.dao.entity.BuildRunEntity;
import com.wyvern.station.infrastructure.dao.mapper.BuildRunMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BuildRunDaoServiceImpl extends ServiceImpl<BuildRunMapper, BuildRunEntity>
        implements BuildRunDaoService {

    @Override
    public void insert(BuildRunEntity entity) {
        baseMapper.insert(entity);
    }

    @Override
    public void updateEntity(BuildRunEntity entity) {
        baseMapper.updateById(entity);
    }

    @Override
    public Optional<BuildRunEntity> findById(Long id) {
        return Optional.ofNullable(getById(id));
    }

    @Override
    public PageInfo<BuildRunEntity> pageByPipeline(Long pipelineId, int page, int size) {
        PageHelper.startPage(page, size);
        LambdaQueryWrapper<BuildRunEntity> q = new LambdaQueryWrapper<BuildRunEntity>()
                .eq(BuildRunEntity::getPipelineId, pipelineId)
                .orderByDesc(BuildRunEntity::getRunNumber);
        return new PageInfo<>(baseMapper.selectList(q));
    }

    @Override
    public Optional<BuildRunEntity> findByContextToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(getOne(new LambdaQueryWrapper<BuildRunEntity>()
                .eq(BuildRunEntity::getContextDownloadToken, token)
                .last("LIMIT 1")));
    }

    @Override
    public List<BuildRunEntity> listByStatusIn(List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return List.of();
        }
        return list(new LambdaQueryWrapper<BuildRunEntity>()
                .in(BuildRunEntity::getStatus, statuses));
    }

    @Override
    public long countByStatusIn(List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return 0L;
        }
        return count(new LambdaQueryWrapper<BuildRunEntity>()
                .in(BuildRunEntity::getStatus, statuses));
    }

    @Override
    public long countByPipelineIdAndStatusIn(Long pipelineId, List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return 0L;
        }
        return count(new LambdaQueryWrapper<BuildRunEntity>()
                .eq(BuildRunEntity::getPipelineId, pipelineId)
                .in(BuildRunEntity::getStatus, statuses));
    }

    @Override
    public int countRunsByPipeline(Long pipelineId) {
        return (int) count(new LambdaQueryWrapper<BuildRunEntity>()
                .eq(BuildRunEntity::getPipelineId, pipelineId));
    }

    @Override
    public Map<Long, BuildRunEntity> findLatestRunByPipelineIds(List<Long> pipelineIds) {
        if (pipelineIds == null || pipelineIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 第一步：参数化 IN 查询，取每条流水线最大 id（兼容 PostgreSQL 与 SQLite）
        List<Map<String, Object>> maxIdRows = listMaps(new QueryWrapper<BuildRunEntity>()
                .select("pipeline_id, MAX(id) AS max_id")
                .in("pipeline_id", pipelineIds)
                .groupBy("pipeline_id"));
        if (maxIdRows.isEmpty()) {
            return Collections.emptyMap();
        }
        // 第二步：按 id 列表批量加载实体
        List<Long> ids = maxIdRows.stream()
                .map(m -> ((Number) m.get("max_id")).longValue())
                .collect(Collectors.toList());
        Map<Long, BuildRunEntity> result = new HashMap<>();
        for (BuildRunEntity r : listByIds(ids)) {
            result.put(r.getPipelineId(), r);
        }
        return result;
    }

    @Override
    public Map<Long, Integer> countByPipelineIds(List<Long> pipelineIds) {
        if (pipelineIds == null || pipelineIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = listMaps(new QueryWrapper<BuildRunEntity>()
                .select("pipeline_id, COUNT(*) AS cnt")
                .in("pipeline_id", pipelineIds)
                .groupBy("pipeline_id"));
        Map<Long, Integer> result = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Object pid = row.get("pipeline_id");
            Object cnt = row.get("cnt");
            if (pid != null && cnt != null) {
                result.put(((Number) pid).longValue(), ((Number) cnt).intValue());
            }
        }
        return result;
    }

    @Override
    public PageInfo<BuildRunEntity> pageSucceeded(int page, int size, List<Filter> filters) {
        PageHelper.startPage(page, size);
        // 先应用用户传入的过滤条件，再追加固定基础条件与排序
        QueryWrapper<BuildRunEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        wrapper.eq("status", "SUCCEEDED")
               .isNotNull("full_image_reference")
               .ne("full_image_reference", "")
               .orderByDesc("finished_at");
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public void deleteByPipelineId(Long pipelineId) {
        remove(new LambdaQueryWrapper<BuildRunEntity>()
                .eq(BuildRunEntity::getPipelineId, pipelineId));
    }
}
