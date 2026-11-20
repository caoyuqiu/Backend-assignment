package com.yunshu.zhixue.module.publicapi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.publicapi.entity.InterviewQuestion;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface InterviewQuestionMapper extends BaseMapper<InterviewQuestion> {

    @Select("SELECT COUNT(*) FROM interview_questions WHERE subject_id = #{subjectId} AND status = 'published'")
    Long countPublishedBySubject(@Param("subjectId") Long subjectId);

    @Select("SELECT DISTINCT difficulty FROM interview_questions WHERE status = 'published' ORDER BY difficulty")
    List<String> listPublishedDifficulties();

    @Select("SELECT DISTINCT difficulty FROM interview_questions "
            + "WHERE subject_id = #{subjectId} AND status = 'published' ORDER BY difficulty")
    List<String> listPublishedDifficultiesBySubject(@Param("subjectId") Long subjectId);
}
