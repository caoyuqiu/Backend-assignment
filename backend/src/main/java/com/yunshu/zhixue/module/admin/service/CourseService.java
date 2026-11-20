package com.yunshu.zhixue.module.admin.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.CourseImportRow;
import com.yunshu.zhixue.module.admin.dto.CourseRequest;
import com.yunshu.zhixue.module.admin.dto.RouteCourseRef;
import com.yunshu.zhixue.module.admin.entity.CourseSubject;
import com.yunshu.zhixue.module.admin.mapper.CourseSubjectMapper;
import com.yunshu.zhixue.module.admin.mapper.RouteCourseMapper;
import com.yunshu.zhixue.module.admin.vo.CourseAdminVO;
import com.yunshu.zhixue.module.admin.vo.CourseImportResult;
import com.yunshu.zhixue.module.admin.vo.ImportRowError;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 课程库管理（A04）：B 站课程外链的增删改查、软删除、多学科关联与 Excel 导入。
 */
@Service
@RequiredArgsConstructor
public class CourseService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;

    private final CourseMapper courseMapper;
    private final SubjectMapper subjectMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final OperationLogService operationLogService;

    public PageResult<CourseAdminVO> list(Long subjectId, String keyword, long page, long pageSize) {
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNull(Course::getDeletedAt);
        if (subjectId != null) {
            wrapper.apply("EXISTS (SELECT 1 FROM course_subjects cs "
                    + "WHERE cs.course_id = courses.id AND cs.subject_id = {0})", subjectId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(Course::getTitle, value).or().like(Course::getUpName, value));
        }
        wrapper.orderByDesc(Course::getCreatedAt);
        Page<Course> result = courseMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return PageResult.from(result, course -> toVO(course, List.of()));
    }

    public CourseAdminVO detail(Long courseId) {
        return toVO(requireCourse(courseId), List.of());
    }

    @Transactional
    public CourseAdminVO create(CourseRequest request, HttpServletRequest servletRequest) {
        List<Long> subjectIds = resolveSubjectIds(request);
        Long primarySubjectId = subjectIds.get(0);
        validateUrl(request.getBilibiliUrl(), "B 站链接");
        if (hasText(request.getCoverUrl())) {
            validateUrl(request.getCoverUrl(), "封面地址");
        }
        Course course = new Course();
        applyFields(course, request);
        course.setSubjectId(primarySubjectId);
        course.setCreatedBy(AuthContext.currentId());
        courseMapper.insert(course);
        syncSubjects(course.getId(), subjectIds);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("course_id", String.valueOf(course.getId()));
        detail.put("subject_ids", subjectIds);
        detail.put("title", course.getTitle());
        detail.put("bilibili_url", course.getBilibiliUrl());
        operationLogService.record("course.create", "course", String.valueOf(course.getId()),
                "success", detail, servletRequest);
        return toVO(course, List.of());
    }

    @Transactional
    public CourseAdminVO update(Long courseId, CourseRequest request, HttpServletRequest servletRequest) {
        Course course = requireCourse(courseId);
        List<Long> subjectIds = resolveSubjectIds(request);
        Long primarySubjectId = subjectIds.get(0);
        validateUrl(request.getBilibiliUrl(), "B 站链接");
        if (hasText(request.getCoverUrl())) {
            validateUrl(request.getCoverUrl(), "封面地址");
        }
        List<String> beforeSubjectIds = courseSubjectMapper.selectList(
                        new LambdaQueryWrapper<CourseSubject>().eq(CourseSubject::getCourseId, courseId))
                .stream().map(link -> String.valueOf(link.getSubjectId())).toList();
        String beforeTitle = course.getTitle();

        courseMapper.update(null, new UpdateWrapper<Course>()
                .eq("id", courseId)
                .isNull("deleted_at")
                .set("subject_id", primarySubjectId)
                .set("title", request.getTitle().trim())
                .set("bilibili_url", request.getBilibiliUrl().trim())
                .set("up_name", trimToNull(request.getUpName()))
                .set("duration_text", trimToNull(request.getDurationText()))
                .set("cover_url", trimToNull(request.getCoverUrl()))
                .set("description", trimToNull(request.getDescription())));
        syncSubjects(courseId, subjectIds);

        List<String> warnings = new ArrayList<>();
        List<RouteCourseRef> routeRefs = routeCourseMapper.findActiveRouteCourses(courseId);
        List<Long> mismatched = routeRefs.stream()
                .filter(ref -> ref.getSubjectId() == null || !subjectIds.contains(ref.getSubjectId()))
                .map(RouteCourseRef::getId)
                .toList();
        int cleaned = 0;
        if (!mismatched.isEmpty()) {
            cleaned = routeCourseMapper.deleteBatchIds(mismatched);
            warnings.add("课程学科已变更，已清理 " + cleaned + " 条与之不匹配的路线引用");
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("course_id", String.valueOf(courseId));
        detail.put("before_subject_ids", beforeSubjectIds);
        detail.put("after_subject_ids", subjectIds);
        detail.put("before_title", beforeTitle);
        detail.put("after_title", request.getTitle().trim());
        detail.put("cleaned_route_course_count", cleaned);
        operationLogService.record("course.update", "course", String.valueOf(courseId),
                "success", detail, servletRequest);
        return toVO(requireCourse(courseId), warnings);
    }

    @Transactional
    public Map<String, Object> delete(Long courseId, HttpServletRequest servletRequest) {
        Course course = requireCourse(courseId);
        long affectedRoutes = nz(routeCourseMapper.countActiveReferences(courseId));
        int cleanedMappings = courseMapper.deleteDimensionMappings(courseId);
        courseMapper.update(null, new UpdateWrapper<Course>()
                .eq("id", courseId)
                .isNull("deleted_at")
                .set("deleted_at", LocalDateTime.now(ZoneOffset.UTC)));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("course_id", String.valueOf(courseId));
        detail.put("title", course.getTitle());
        detail.put("affected_route_count", affectedRoutes);
        detail.put("cleaned_mapping_count", cleanedMappings);
        operationLogService.record("course.delete", "course", String.valueOf(courseId),
                "success", detail, servletRequest);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deleted", true);
        result.put("affected_route_count", affectedRoutes);
        result.put("cleaned_mapping_count", cleanedMappings);
        return result;
    }

    @Transactional
    public CourseImportResult importCourses(MultipartFile file, HttpServletRequest servletRequest) {
        validateImportFile(file);
        List<CourseImportRow> rows;
        try (InputStream inputStream = file.getInputStream()) {
            rows = EasyExcel.read(inputStream).head(CourseImportRow.class).sheet().doReadSync();
        } catch (Exception e) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "无法解析 Excel 文件，请使用模板格式");
        }
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "文件内容为空");
        }
        if (rows.size() > MAX_IMPORT_ROWS) {
            throw new BizException(ErrorCode.IMPORT_ROW_LIMIT_EXCEEDED);
        }

        Map<String, Subject> subjectsByName = subjectMapper.selectList(null).stream()
                .collect(Collectors.toMap(subject -> subject.getName().trim(),
                        Function.identity(), (a, b) -> a));
        List<ImportRowError> errors = new ArrayList<>();
        List<PendingCourse> toInsert = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2;
            CourseImportRow row = rows.get(i);
            String title = trimToNull(row.getTitle());
            if (title == null) {
                errors.add(new ImportRowError(rowNum, "课程标题不能为空"));
                continue;
            }
            if (title.length() > 200) {
                errors.add(new ImportRowError(rowNum, "课程标题超过 200 个字符"));
                continue;
            }
            String subjectRaw = trimToNull(row.getSubjectName());
            if (subjectRaw == null) {
                errors.add(new ImportRowError(rowNum, "所属学科不能为空"));
                continue;
            }
            List<String> subjectNames = Arrays.stream(subjectRaw.split("[,，;；]"))
                    .map(String::trim).filter(name -> !name.isEmpty()).distinct().toList();
            List<Long> subjectIds = new ArrayList<>();
            String missing = null;
            for (String name : subjectNames) {
                Subject subject = subjectsByName.get(name);
                if (subject == null) {
                    missing = name;
                    break;
                }
                subjectIds.add(subject.getId());
            }
            if (missing != null) {
                errors.add(new ImportRowError(rowNum, "所属学科不存在：" + missing));
                continue;
            }
            if (subjectIds.isEmpty()) {
                errors.add(new ImportRowError(rowNum, "所属学科不能为空"));
                continue;
            }
            String url = trimToNull(row.getBilibiliUrl());
            String urlError = urlError(url);
            if (urlError != null) {
                errors.add(new ImportRowError(rowNum, "B 站链接" + urlError));
                continue;
            }
            String cover = trimToNull(row.getCoverUrl());
            if (cover != null) {
                String coverError = urlError(cover);
                if (coverError != null) {
                    errors.add(new ImportRowError(rowNum, "封面地址" + coverError));
                    continue;
                }
            }
            Course course = new Course();
            course.setSubjectId(subjectIds.get(0));
            course.setTitle(title);
            course.setBilibiliUrl(url);
            course.setUpName(trimToNull(row.getUpName()));
            course.setDurationText(trimToNull(row.getDurationText()));
            course.setCoverUrl(cover);
            course.setCreatedBy(AuthContext.currentId());
            toInsert.add(new PendingCourse(course, subjectIds));
        }

        if (!errors.isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("total_rows", rows.size());
            details.put("success_count", 0);
            details.put("failure_count", errors.size());
            details.put("errors", errors);
            throw new BizException(ErrorCode.IMPORT_VALIDATION_FAILED,
                    "导入校验失败，共 " + errors.size() + " 行有误", details);
        }

        List<String> createdIds = new ArrayList<>();
        for (PendingCourse pending : toInsert) {
            courseMapper.insert(pending.course());
            syncSubjects(pending.course().getId(), pending.subjectIds());
            createdIds.add(String.valueOf(pending.course().getId()));
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("total_rows", rows.size());
        detail.put("success_count", toInsert.size());
        operationLogService.record("course.import", "course", null, "success", detail, servletRequest);
        return new CourseImportResult(rows.size(), toInsert.size(), 0, List.of(), createdIds);
    }

    public void writeTemplate(HttpServletResponse response) {
        List<List<String>> head = List.of(
                List.of("课程标题"), List.of("所属学科"), List.of("B站链接"),
                List.of("UP 主"), List.of("时长"), List.of("封面地址"));
        List<List<String>> rows = List.of(List.of(
                "示例课程", "AI 应用与智能体开发,AI 大模型开发",
                "https://www.bilibili.com/video/BV1xx411c7mD",
                "示例 UP 主", "12:34", "https://example.com/cover.jpg"));
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=course_import_template.xlsx");
        try {
            EasyExcel.write(response.getOutputStream()).head(head).sheet("课程导入").doWrite(rows);
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXPORT_FILE_GENERATION_FAILED, "模板生成失败");
        }
    }

    private List<Long> resolveSubjectIds(CourseRequest request) {
        List<Long> raw = request.getSubjectIds();
        if (raw == null || raw.isEmpty()) {
            if (request.getSubjectId() == null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请至少选择一个学科");
            }
            raw = List.of(request.getSubjectId());
        }
        LinkedHashSet<Long> distinct = new LinkedHashSet<>();
        for (Long subjectId : raw) {
            if (subjectId != null) {
                distinct.add(subjectId);
            }
        }
        if (distinct.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请至少选择一个学科");
        }
        List<Long> subjectIds = new ArrayList<>(distinct);
        for (Long subjectId : subjectIds) {
            requireSubject(subjectId);
        }
        return subjectIds;
    }

    private void syncSubjects(Long courseId, List<Long> subjectIds) {
        courseSubjectMapper.delete(new LambdaQueryWrapper<CourseSubject>()
                .eq(CourseSubject::getCourseId, courseId));
        int order = 1;
        for (Long subjectId : subjectIds) {
            CourseSubject link = new CourseSubject();
            link.setCourseId(courseId);
            link.setSubjectId(subjectId);
            link.setSortOrder(order++);
            courseSubjectMapper.insert(link);
        }
    }

    private void validateImportFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "请选择要导入的 Excel 文件");
        }
        String name = file.getOriginalFilename() == null ? ""
                : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".xlsx")) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "仅支持 .xlsx 文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "文件超过 10MB");
        }
    }

    private void applyFields(Course course, CourseRequest request) {
        course.setTitle(request.getTitle().trim());
        course.setBilibiliUrl(request.getBilibiliUrl().trim());
        course.setUpName(trimToNull(request.getUpName()));
        course.setDurationText(trimToNull(request.getDurationText()));
        course.setCoverUrl(trimToNull(request.getCoverUrl()));
        course.setDescription(trimToNull(request.getDescription()));
    }

    private void validateUrl(String url, String label) {
        String error = urlError(url);
        if (error != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, label + error);
        }
    }

    private String urlError(String url) {
        if (url == null || url.isBlank()) {
            return "不能为空";
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null
                    || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                return "必须是合法的 http/https 地址";
            }
            return null;
        } catch (URISyntaxException e) {
            return "格式不正确";
        }
    }

    private Course requireCourse(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || course.getDeletedAt() != null) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        return course;
    }

    private Subject requireSubject(Long subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        return subject;
    }

    private CourseAdminVO toVO(Course course, List<String> warnings) {
        List<CourseSubject> links = courseSubjectMapper.selectList(
                new LambdaQueryWrapper<CourseSubject>()
                        .eq(CourseSubject::getCourseId, course.getId())
                        .orderByAsc(CourseSubject::getSortOrder)
                        .orderByAsc(CourseSubject::getId));
        List<Long> subjectIds = links.stream().map(CourseSubject::getSubjectId).toList();
        if (subjectIds.isEmpty() && course.getSubjectId() != null) {
            subjectIds = List.of(course.getSubjectId());
        }
        Set<Long> distinctIds = new LinkedHashSet<>(subjectIds);
        Map<Long, String> names = distinctIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(distinctIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Subject::getName));
        List<String> stringIds = subjectIds.stream().map(String::valueOf).toList();
        List<String> subjectNames = subjectIds.stream()
                .map(names::get).filter(Objects::nonNull).toList();
        Long primaryId = subjectIds.isEmpty() ? null : subjectIds.get(0);
        String primaryName = primaryId == null ? null : names.get(primaryId);
        return new CourseAdminVO(
                String.valueOf(course.getId()),
                primaryId == null ? null : String.valueOf(primaryId),
                primaryName,
                stringIds,
                subjectNames,
                course.getTitle(),
                course.getBilibiliUrl(),
                course.getUpName(),
                course.getDurationText(),
                course.getCoverUrl(),
                course.getDescription(),
                course.getCreatedBy() == null ? null : String.valueOf(course.getCreatedBy()),
                toInstant(course.getCreatedAt()),
                toInstant(course.getUpdatedAt()),
                nz(routeCourseMapper.countActiveReferences(course.getId())),
                warnings
        );
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    private record PendingCourse(Course course, List<Long> subjectIds) {
    }
}
