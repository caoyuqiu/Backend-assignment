package com.yunshu.zhixue.module.admin.mapper;

import com.yunshu.zhixue.module.admin.vo.DimensionStatsRow;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 能力维度使用统计。
 */
public interface DimensionStatsMapper {

    @Select("SELECT dimension_id AS dimensionId, COUNT(*) AS total FROM questions GROUP BY dimension_id")
    List<DimensionStatsRow> countQuestionsByDimension();

    @Select("SELECT dimension_id AS dimensionId, COUNT(*) AS total FROM interview_questions GROUP BY dimension_id")
    List<DimensionStatsRow> countInterviewQuestionsByDimension();
}
