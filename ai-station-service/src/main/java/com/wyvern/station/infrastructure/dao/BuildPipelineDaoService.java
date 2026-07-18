package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.BuildPipelineEntity;
import com.github.pagehelper.PageInfo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 功能说明：构建流水线 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
public interface BuildPipelineDaoService {

    /**
     * 功能说明：新增构建流水线
     *
     * @param entity 实体
     */
    void insert(BuildPipelineEntity entity);

    /**
     * 功能说明：根据主键更新构建流水线
     *
     * @param entity 待更新的实体
     */
    void updateEntity(BuildPipelineEntity entity);

    /**
     * 功能说明：根据主键查询构建流水线
     *
     * @param id 主键 ID
     * @return 实体 Optional，不存在时为空
     */
    Optional<BuildPipelineEntity> findById(Long id);

    /**
     * 功能说明：分页查询构建流水线列表，按创建时间倒序
     *
     * @param page 页码（从 1 开始）
     * @param size 每页大小
     * @return 分页结果
     */
    PageInfo<BuildPipelineEntity> page(int page, int size);

    /**
     * 功能说明：根据主键集合批量查询构建流水线列表
     *
     * @param ids 主键 ID 集合
     * @return 实体列表
     */
    List<BuildPipelineEntity> findByIds(Collection<Long> ids);

    /**
     * 功能说明：根据主键删除构建流水线
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);

    /**
     * 功能说明：在当前事务内对指定流水线行加排他锁（SELECT … FOR UPDATE），防止并发触发构建时 run_number 重复。
     * <p>SQLite 不支持 FOR UPDATE，异常会被忽略（SQLite 写操作本身已串行）。</p>
     *
     * @param id 流水线主键 ID
     */
    void lockById(Long id);

    /**
     * 功能说明：判断指定名称的构建流水线是否已存在
     *
     * @param name 流水线名称
     * @return 存在返回 {@code true}，否则返回 {@code false}
     */
    boolean existsByName(String name);
}
