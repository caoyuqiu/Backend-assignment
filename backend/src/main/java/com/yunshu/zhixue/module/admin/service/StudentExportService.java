package com.yunshu.zhixue.module.admin.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.ExportApprovalRequest;
import com.yunshu.zhixue.module.admin.dto.StudentExportRequest;
import com.yunshu.zhixue.module.admin.dto.StudentPlaintextExportRequest;
import com.yunshu.zhixue.module.admin.entity.AdminUser;
import com.yunshu.zhixue.module.admin.entity.Student;
import com.yunshu.zhixue.module.admin.entity.StudentExport;
import com.yunshu.zhixue.module.admin.mapper.AdminUserMapper;
import com.yunshu.zhixue.module.admin.mapper.InterviewSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentExportMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMapper;
import com.yunshu.zhixue.module.admin.vo.ExportRequestVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.PermissionCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 学员导出（A11）：脱敏导出记录、明文导出申请/审批、文件生成与下载。
 */
@Service
@RequiredArgsConstructor
public class StudentExportService {

    private static final String TYPE_MASKED = "masked";
    private static final String TYPE_PLAINTEXT = "plaintext";
    private static final List<String> ALLOWED_FIELDS = List.of(
            "nickname", "phone", "created_at", "learning_days", "answered_count", "interview_count");
    private static final Map<String, String> FIELD_LABELS = Map.of(
            "nickname", "昵称",
            "phone", "手机号",
            "created_at", "注册时间",
            "learning_days", "学习天数",
            "answered_count", "刷题数",
            "interview_count", "面试数");
    private static final DateTimeFormatter EXPORT_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Asia/Shanghai"));
    private static final Path EXPORT_ROOT = Path.of("storage", "exports").toAbsolutePath().normalize();

    private final StudentExportMapper exportMapper;
    private final StudentMapper studentMapper;
    private final AdminUserMapper adminUserMapper;
    private final StudentLearningEventMapper learningEventMapper;
    private final PracticeSessionMapper practiceSessionMapper;
    private final InterviewSessionMapper interviewSessionMapper;
    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ExportRequestVO createMasked(StudentExportRequest request, HttpServletRequest servletRequest) {
        StudentExportRequest.Filters filters = request == null ? null : request.getFilters();
        List<String> fields = resolveFields(request == null ? null : request.getFieldScope());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        StudentExport export = new StudentExport();
        export.setExportType(TYPE_MASKED);
        export.setStatus("approved");
        export.setRequestedBy(AuthContext.currentId());
        export.setApprovedBy(AuthContext.currentId());
        export.setApprovedAt(now);
        export.setFieldScope(writeJson(fields));
        export.setFilters(writeJson(filters));
        export.setDownloadCount(0);
        exportMapper.insert(export);

        List<Student> students = loadStudents(filters);
        String fileName = writeFile(export.getId(), students, fields, true);
        exportMapper.update(null, new UpdateWrapper<StudentExport>()
                .eq("id", export.getId())
                .set("file_path", fileName)
                .set("file_expires_at", now.plusHours(24)));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("export_request_id", String.valueOf(export.getId()));
        detail.put("export_type", TYPE_MASKED);
        detail.put("count", students.size());
        detail.put("field_scope", fields);
        detail.put("filters", filters);
        operationLogService.record("student.export_masked", "student_export",
                String.valueOf(export.getId()), "success", detail, servletRequest);
        return toVO(requireExport(export.getId()));
    }

    @Transactional
    public ExportRequestVO applyPlaintext(StudentPlaintextExportRequest request,
                                          HttpServletRequest servletRequest) {
        String purpose = trimToNull(request.getPurpose());
        if (purpose == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请填写导出用途");
        }
        List<String> fields = resolveFields(request.getFieldScope());
        StudentExport export = new StudentExport();
        export.setExportType(TYPE_PLAINTEXT);
        export.setStatus("pending");
        export.setRequestedBy(AuthContext.currentId());
        export.setPurpose(purpose);
        export.setFieldScope(writeJson(fields));
        export.setFilters(writeJson(request.getFilters()));
        export.setDownloadCount(0);
        exportMapper.insert(export);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("export_request_id", String.valueOf(export.getId()));
        detail.put("export_type", TYPE_PLAINTEXT);
        detail.put("purpose", purpose);
        detail.put("field_scope", fields);
        detail.put("filters", request.getFilters());
        operationLogService.record("student.export_plaintext.apply", "student_export",
                String.valueOf(export.getId()), "success", detail, servletRequest);
        return toVO(requireExport(export.getId()));
    }

    public PageResult<ExportRequestVO> list(String exportType, String status, long page, long pageSize) {
        LambdaQueryWrapper<StudentExport> wrapper = new LambdaQueryWrapper<>();
        if (hasText(exportType)) {
            wrapper.eq(StudentExport::getExportType, exportType.trim());
        }
        if (hasText(status)) {
            wrapper.eq(StudentExport::getStatus, status.trim());
        }
        if (!canViewAll()) {
            wrapper.eq(StudentExport::getRequestedBy, AuthContext.currentId());
        }
        wrapper.orderByDesc(StudentExport::getCreatedAt);
        Page<StudentExport> result = exportMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Map<Long, String> adminNames = adminNames(result.getRecords());
        return PageResult.from(result, export -> toVO(export, adminNames));
    }

    public ExportRequestVO detail(Long exportId) {
        StudentExport export = requireExport(exportId);
        checkScope(export);
        return toVO(export);
    }

    @Transactional
    public ExportRequestVO approve(Long exportId, ExportApprovalRequest request,
                                   HttpServletRequest servletRequest) {
        StudentExport export = requireExport(exportId);
        if (!TYPE_PLAINTEXT.equals(export.getExportType())) {
            throw new BizException(ErrorCode.EXPORT_STATUS_CONFLICT, "只有明文导出需要审批");
        }
        if (!"pending".equals(export.getStatus())) {
            throw new BizException(ErrorCode.EXPORT_STATUS_CONFLICT);
        }
        Long currentId = AuthContext.currentId();
        if (Objects.equals(export.getRequestedBy(), currentId)) {
            throw new BizException(ErrorCode.EXPORT_SELF_APPROVAL_FORBIDDEN);
        }
        String decision = request.getDecision() == null ? "" : request.getDecision().trim();
        if (!"approved".equals(decision) && !"rejected".equals(decision)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "decision 只能为 approved 或 rejected");
        }
        String comment = trimToNull(request.getComment());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if ("approved".equals(decision)) {
            StudentExportRequest.Filters filters = readFilters(export.getFilters());
            List<String> fields = readFields(export.getFieldScope());
            List<Student> students = loadStudents(filters);
            String fileName = writeFile(export.getId(), students, fields, false);
            exportMapper.update(null, new UpdateWrapper<StudentExport>()
                    .eq("id", exportId)
                    .set("status", "approved")
                    .set("approved_by", currentId)
                    .set("approved_at", now)
                    .set("file_path", fileName)
                    .set("file_expires_at", now.plusHours(24)));
        } else {
            exportMapper.update(null, new UpdateWrapper<StudentExport>()
                    .eq("id", exportId)
                    .set("status", "rejected")
                    .set("approved_by", currentId)
                    .set("approved_at", now)
                    .set("file_path", null)
                    .set("file_expires_at", null));
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("export_request_id", String.valueOf(exportId));
        detail.put("decision", decision);
        detail.put("comment", comment);
        operationLogService.record("student.export_plaintext.approve", "student_export",
                String.valueOf(exportId), "success", detail, servletRequest);
        return toVO(requireExport(exportId));
    }

    @Transactional(noRollbackFor = BizException.class)
    public void download(Long exportId, HttpServletResponse response,
                         HttpServletRequest servletRequest) throws IOException {
        StudentExport export = requireExport(exportId);
        checkDownloadScope(export);
        if ("expired".equals(export.getStatus())) {
            throw new BizException(ErrorCode.EXPORT_EXPIRED);
        }
        if (!"approved".equals(export.getStatus())) {
            throw new BizException(ErrorCode.EXPORT_NOT_READY);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (export.getFileExpiresAt() != null && now.isAfter(export.getFileExpiresAt())) {
            exportMapper.update(null, new UpdateWrapper<StudentExport>()
                    .eq("id", exportId)
                    .set("status", "expired"));
            throw new BizException(ErrorCode.EXPORT_EXPIRED);
        }
        if (TYPE_PLAINTEXT.equals(export.getExportType())
                && export.getDownloadCount() != null && export.getDownloadCount() >= 1) {
            throw new BizException(ErrorCode.EXPORT_DOWNLOAD_LIMIT_REACHED);
        }
        if (!hasText(export.getFilePath())) {
            throw new BizException(ErrorCode.EXPORT_NOT_READY);
        }
        Path file = EXPORT_ROOT.resolve(export.getFilePath()).normalize();
        if (!file.startsWith(EXPORT_ROOT) || !Files.exists(file)) {
            throw new BizException(ErrorCode.EXPORT_FILE_GENERATION_FAILED, "导出文件不存在，请重新发起导出");
        }
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition",
                "attachment;filename=students_" + export.getExportType() + "_" + exportId + ".xlsx");
        Files.copy(file, response.getOutputStream());
        response.getOutputStream().flush();

        int downloadCount = export.getDownloadCount() == null ? 0 : export.getDownloadCount();
        exportMapper.update(null, new UpdateWrapper<StudentExport>()
                .eq("id", exportId)
                .set("download_count", downloadCount + 1)
                .set("last_downloaded_at", now));
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("export_request_id", String.valueOf(exportId));
        detail.put("export_type", export.getExportType());
        detail.put("download_count", downloadCount + 1);
        operationLogService.record("student.export.download", "student_export",
                String.valueOf(exportId), "success", detail, servletRequest);
    }

    private List<Student> loadStudents(StudentExportRequest.Filters filters) {
        LambdaQueryWrapper<Student> wrapper = new LambdaQueryWrapper<>();
        if (filters != null && hasText(filters.getStatus())) {
            wrapper.eq(Student::getStatus, filters.getStatus().trim());
        }
        if (filters != null && hasText(filters.getKeyword())) {
            String keyword = filters.getKeyword().trim();
            wrapper.and(w -> w.like(Student::getNickname, keyword).or().like(Student::getPhone, keyword));
        }
        wrapper.orderByDesc(Student::getCreatedAt);
        return studentMapper.selectList(wrapper);
    }

    private String writeFile(Long exportId, List<Student> students, List<String> fields, boolean masked) {
        try {
            Files.createDirectories(EXPORT_ROOT);
            String fileName = "student_export_" + exportId + ".xlsx";
            Path path = EXPORT_ROOT.resolve(fileName);
            List<List<String>> head = fields.stream()
                    .map(field -> List.of("phone".equals(field) && masked ? "手机号（脱敏）" : FIELD_LABELS.get(field)))
                    .toList();
            List<List<Object>> rows = new ArrayList<>();
            for (Student student : students) {
                List<Object> row = new ArrayList<>();
                for (String field : fields) {
                    row.add(fieldValue(student, field, masked));
                }
                rows.add(row);
            }
            EasyExcel.write(path.toFile()).head(head).sheet("学员列表").doWrite(rows);
            return fileName;
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXPORT_FILE_GENERATION_FAILED, "导出文件生成失败");
        }
    }

    private Object fieldValue(Student student, String field, boolean masked) {
        return switch (field) {
            case "nickname" -> student.getNickname();
            case "phone" -> masked ? maskPhone(student.getPhone()) : student.getPhone();
            case "created_at" -> student.getCreatedAt() == null ? ""
                    : EXPORT_TIME.format(student.getCreatedAt().toInstant(ZoneOffset.UTC));
            case "learning_days" -> nz(learningEventMapper.countLearningDaysByStudent(student.getId()));
            case "answered_count" -> nz(practiceSessionMapper.sumAnsweredByStudent(student.getId()));
            case "interview_count" -> nz(interviewSessionMapper.countCompletedByStudent(student.getId()));
            default -> "";
        };
    }

    private List<String> resolveFields(List<String> input) {
        List<String> fields = input == null || input.isEmpty() ? ALLOWED_FIELDS : input;
        List<String> normalized = fields.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(field -> !field.isEmpty())
                .distinct()
                .toList();
        if (normalized.isEmpty() || !ALLOWED_FIELDS.containsAll(normalized)) {
            throw new BizException(ErrorCode.EXPORT_FIELD_SCOPE_INVALID);
        }
        return normalized;
    }

    private void checkScope(StudentExport export) {
        if (!canViewAll() && !Objects.equals(export.getRequestedBy(), AuthContext.currentId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    private void checkDownloadScope(StudentExport export) {
        Long currentId = AuthContext.currentId();
        boolean owner = Objects.equals(export.getRequestedBy(), currentId);
        if (TYPE_PLAINTEXT.equals(export.getExportType())) {
            if (!owner) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
            return;
        }
        if (!owner && !AuthContext.hasPermission(PermissionCode.STUDENT_EXPORT_MASKED.getCode())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    private boolean canViewAll() {
        return AuthContext.hasPermission(PermissionCode.STUDENT_EXPORT_PLAINTEXT_APPROVE.getCode());
    }

    private ExportRequestVO toVO(StudentExport export) {
        Map<Long, String> names = adminNames(List.of(export));
        return toVO(export, names);
    }

    private ExportRequestVO toVO(StudentExport export, Map<Long, String> adminNames) {
        return new ExportRequestVO(
                String.valueOf(export.getId()),
                export.getExportType(),
                export.getStatus(),
                idString(export.getRequestedBy()),
                adminNames.get(export.getRequestedBy()),
                idString(export.getApprovedBy()),
                adminNames.get(export.getApprovedBy()),
                export.getPurpose(),
                readFields(export.getFieldScope()),
                toInstant(export.getFileExpiresAt()),
                export.getDownloadCount() == null ? 0 : export.getDownloadCount(),
                toInstant(export.getLastDownloadedAt()),
                toInstant(export.getApprovedAt()),
                toInstant(export.getCreatedAt())
        );
    }

    private Map<Long, String> adminNames(List<StudentExport> exports) {
        Set<Long> ids = exports.stream()
                .flatMap(export -> java.util.stream.Stream.of(export.getRequestedBy(), export.getApprovedBy()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return adminUserMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(AdminUser::getId,
                        admin -> hasText(admin.getDisplayName()) ? admin.getDisplayName() : admin.getUsername(),
                        (a, b) -> a));
    }

    private StudentExport requireExport(Long exportId) {
        StudentExport export = exportMapper.selectById(exportId);
        if (export == null) {
            throw new BizException(ErrorCode.EXPORT_REQUEST_NOT_FOUND);
        }
        return export;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请求参数序列化失败");
        }
    }

    private StudentExportRequest.Filters readFilters(String json) {
        if (!hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, StudentExportRequest.Filters.class);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> readFields(String json) {
        if (!hasText(json)) {
            return ALLOWED_FIELDS;
        }
        try {
            List<String> fields = objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
            return fields == null || fields.isEmpty() ? ALLOWED_FIELDS : fields;
        } catch (Exception e) {
            return ALLOWED_FIELDS;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
