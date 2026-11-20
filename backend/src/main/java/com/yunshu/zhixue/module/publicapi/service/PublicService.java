package com.yunshu.zhixue.module.publicapi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.publicapi.vo.DimensionVO;
import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 公开参考数据服务（学科、能力维度）。作为分层与 MyBatis-Plus 查询的参考实现。
 */
@Service
@RequiredArgsConstructor
public class PublicService {

    private final SubjectMapper subjectMapper;
    private final AbilityDimensionMapper abilityDimensionMapper;

    public List<SubjectVO> listSubjects() {
        List<Subject> subjects = subjectMapper.selectList(
                new LambdaQueryWrapper<Subject>().orderByAsc(Subject::getSortOrder));
        return subjects.stream().map(SubjectVO::from).toList();
    }

    public List<DimensionVO> listDimensions() {
        List<AbilityDimension> dimensions = abilityDimensionMapper.selectList(
                new LambdaQueryWrapper<AbilityDimension>().orderByAsc(AbilityDimension::getSortOrder));
        return dimensions.stream().map(DimensionVO::from).toList();
    }
}
