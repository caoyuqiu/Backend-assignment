package com.yunshu.zhixue.module.publicapi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface StageMapper extends BaseMapper<Stage> {

    @Select("SELECT COUNT(*) FROM questions WHERE stage_id = #{stageId}")
    Long countQuestions(@Param("stageId") Long stageId);

    @Select("SELECT COUNT(*) FROM dimension_mappings WHERE target_type = 'stage' AND target_id = #{stageId}")
    Long countDimensionMappings(@Param("stageId") Long stageId);

    @Select("SELECT COUNT(*) FROM practice_sessions WHERE stage_id = #{stageId}")
    Long countPracticeSessions(@Param("stageId") Long stageId);
}
