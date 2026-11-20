package com.yunshu.zhixue.module.publicapi.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.publicapi.service.PublicService;
import com.yunshu.zhixue.module.publicapi.vo.DimensionVO;
import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 公开接口（无需登录）。示例：学科列表、能力维度列表，验证 DB 连通与统一响应格式。
 */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicController {

    private final PublicService publicService;

    @GetMapping("/ping")
    public ApiResult<Map<String, Object>> ping() {
        return ApiResult.ok(Map.of("pong", true));
    }

    @GetMapping("/subjects")
    public ApiResult<List<SubjectVO>> subjects() {
        return ApiResult.ok(publicService.listSubjects());
    }

    @GetMapping("/dimensions")
    public ApiResult<List<DimensionVO>> dimensions() {
        return ApiResult.ok(publicService.listDimensions());
    }
}
