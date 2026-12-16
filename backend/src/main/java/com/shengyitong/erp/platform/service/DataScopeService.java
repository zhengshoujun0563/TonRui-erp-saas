package com.shengyitong.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.master.entity.MstDepartment;
import com.shengyitong.erp.master.entity.MstEmployee;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.entity.MstWarehouse;
import com.shengyitong.erp.master.mapper.MstDepartmentMapper;
import com.shengyitong.erp.master.mapper.MstEmployeeMapper;
import com.shengyitong.erp.master.mapper.MstPartnerMapper;
import com.shengyitong.erp.master.mapper.MstWarehouseMapper;
import com.shengyitong.erp.platform.entity.SysMemberDataScope;
import com.shengyitong.erp.platform.entity.SysMemberRole;
import com.shengyitong.erp.platform.entity.SysRole;
import com.shengyitong.erp.platform.entity.SysTenantMember;
import com.shengyitong.erp.platform.mapper.SysMemberDataScopeMapper;
import com.shengyitong.erp.platform.mapper.SysMemberRoleMapper;
import com.shengyitong.erp.platform.mapper.SysRoleMapper;
import com.shengyitong.erp.platform.mapper.SysTenantMemberMapper;
import com.shengyitong.erp.system.entity.SysBookOption;
import com.shengyitong.erp.system.mapper.SysBookOptionMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 数据权限运行时闭环（BR-SYS-003）。
 * 老板角色不受限；个人规则覆盖角色；多角色取并集；没有配置行时保持全部，避免历史账套被锁死。
 * 已配置的指定/本人/本部门必须拒绝范围外数据，未知模式也拒绝。
 */
@Service
public class DataScopeService {

    public enum DocAccess { FULL, PARTIAL, HIDDEN }

    public static final List<String> RESOURCES = List.of("WAREHOUSE", "DEPARTMENT", "SALESMAN", "PARTNER", "DOCUMENT");

    private static final Map<String, Set<String>> MODES = Map.of(
            "WAREHOUSE", Set.of("ALL", "SPECIFIED"),
            "DEPARTMENT", Set.of("ALL", "SELF_ONLY", "DEPT_ONLY", "SPECIFIED"),
            "SALESMAN", Set.of("ALL", "SELF_ONLY", "DEPT_ONLY", "SPECIFIED"),
            "PARTNER", Set.of("ALL", "SELF_ONLY", "DEPT_ONLY", "SPECIFIED"),
            "DOCUMENT", Set.of("ALL", "SELF_ONLY", "DEPT_ONLY", "SPECIFIED")
    );

    private static final String CACHE_KEY = "syt.dataScope.snap";
    private static final String PARTIAL_OPTION = "partial_detail_perm_mode";

    private final SysMemberDataScopeMapper dataScopeMapper;
    private final SysMemberRoleMapper memberRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysTenantMemberMapper memberMapper;
    private final MstEmployeeMapper employeeMapper;
    private final MstWarehouseMapper warehouseMapper;
    private final MstDepartmentMapper departmentMapper;
    private final MstPartnerMapper partnerMapper;
    private final SysBookOptionMapper optionMapper;
    private final ObjectMapper objectMapper;

    public DataScopeService(SysMemberDataScopeMapper dataScopeMapper,
                            SysMemberRoleMapper memberRoleMapper,
                            SysRoleMapper roleMapper,
                            SysTenantMemberMapper memberMapper,
                            MstEmployeeMapper employeeMapper,
                            MstWarehouseMapper warehouseMapper,
                            MstDepartmentMapper departmentMapper,
                            MstPartnerMapper partnerMapper,
                            SysBookOptionMapper optionMapper,
                            ObjectMapper objectMapper) {
        this.dataScopeMapper = dataScopeMapper;
        this.memberRoleMapper = memberRoleMapper;
        this.roleMapper = roleMapper;
        this.memberMapper = memberMapper;
        this.employeeMapper = employeeMapper;
        this.warehouseMapper = warehouseMapper;
        this.departmentMapper = departmentMapper;
        this.partnerMapper = partnerMapper;
        this.optionMapper = optionMapper;
        this.objectMapper = objectMapper;
    }

    public boolean warehouseUnrestricted() {
        return snap().warehouse().unrestricted();
    }

    public boolean warehouseAllowed(Long warehouseId) {
        return snap().warehouse().allowsPlainId(warehouseId);
    }

    public void assertWarehouse(Long warehouseId) {
        if (warehouseId == null || !warehouseAllowed(warehouseId)) {
            throw forbidden("无权访问该仓库数据");
        }
    }

    public void assertCanCreateWarehouse() {
        if (!warehouseUnrestricted()) {
            throw forbidden("没有全部仓库权限，不能新增仓库");
        }
    }

    public boolean departmentAllowed(Long deptId) {
        Snap snap = snap();
        return snap.department().allowsDepartment(deptId, snap.myDeptId());
    }

    public void assertDepartment(Long deptId) {
        if (!departmentAllowed(deptId)) {
            throw forbidden("无权访问该部门数据");
        }
    }

    public void assertCanCreateDepartment() {
        if (!snap().department().unrestricted()) {
            throw forbidden("没有全部部门权限，不能新增部门");
        }
    }

    public boolean employeeVisible(Long employeeId, Long deptId, boolean salesman) {
        Snap snap = snap();
        if (!snap.department().allowsDepartment(deptId, snap.myDeptId())) {
            return false;
        }
        if (!salesman) {
            return true;
        }
        return snap.salesman().allowsSalesman(employeeId, deptId, snap.myEmployeeId(), snap.myDeptId());
    }

    public void assertEmployeeAccessible(Long employeeId) {
        if (employeeId == null) {
            return;
        }
        MstEmployee employee = findEmployee(employeeId);
        if (employee == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "员工不存在");
        }
        if (!employeeVisible(employee.getId(), employee.getDeptId(), Boolean.TRUE.equals(employee.getIsSalesman()))) {
            throw forbidden("无权访问该员工数据");
        }
    }

    public void assertCanCreateEmployee(Long deptId, boolean salesman) {
        Snap snap = snap();
        if (!snap.department().allowsDepartment(deptId, snap.myDeptId())) {
            throw forbidden("无权在该部门新增员工");
        }
        if (!salesman || snap.salesman().unrestricted()) {
            return;
        }
        if (snap.salesman().dept() && snap.myDeptId() != null && snap.myDeptId().equals(deptId)) {
            return;
        }
        throw forbidden("当前业务员数据权限不允许新增业务员");
    }

    public boolean partnerVisible(Long partnerId, Long deptId, Long salesmanId) {
        Snap snap = snap();
        if (!snap.partner().allowsPartner(partnerId, deptId, salesmanId, snap.myEmployeeId(), snap.myDeptId())) {
            return false;
        }
        if (!snap.department().allowsDepartment(deptId, snap.myDeptId())) {
            return false;
        }
        if (salesmanId == null) {
            return snap.salesman().unrestricted();
        }
        return snap.salesman().allowsSalesman(salesmanId, snap.empDept().get(salesmanId), snap.myEmployeeId(), snap.myDeptId());
    }

    public void assertPartnerAccessible(Long partnerId) {
        MstPartner partner = findPartner(partnerId);
        if (partner == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "往来单位不存在");
        }
        if (!partnerVisible(partner.getId(), partner.getDeptId(), partner.getSalesmanId())) {
            throw forbidden("无权访问该往来单位");
        }
    }

    public void assertCanPlacePartner(Long partnerId, Long deptId, Long salesmanId, Long defaultWarehouseId) {
        if (!partnerVisible(partnerId, deptId, salesmanId)) {
            throw forbidden("往来单位不在当前数据权限范围内");
        }
        if (defaultWarehouseId != null) {
            assertWarehouse(defaultWarehouseId);
        }
    }

    public boolean partnerDataUnrestricted() {
        Snap snap = snap();
        return snap.partner().unrestricted() && snap.salesman().unrestricted() && snap.department().unrestricted();
    }

    public boolean documentsOpen() {
        Snap snap = snap();
        return snap.document().unrestricted() && snap.warehouse().unrestricted();
    }

    public DocAccess assessDocument(Long createdBy, Collection<Long> warehouseIds) {
        Snap snap = snap();
        Long creatorDept = snap.memberDept().get(createdBy);
        if (!snap.document().allowsCreator(createdBy, creatorDept, snap.myMemberId(), snap.myDeptId())) {
            return DocAccess.HIDDEN;
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (warehouseIds != null) {
            for (Long id : warehouseIds) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            return snap.warehouse().unrestricted() ? DocAccess.FULL : DocAccess.HIDDEN;
        }
        int allowed = 0;
        for (Long id : ids) {
            if (snap.warehouse().allowsPlainId(id)) {
                allowed++;
            }
        }
        if (allowed == ids.size()) {
            return DocAccess.FULL;
        }
        if (allowed == 0) {
            return DocAccess.HIDDEN;
        }
        return snap.filterDetails() ? DocAccess.PARTIAL : DocAccess.HIDDEN;
    }

    /** 付款单等没有仓库维度的单据，只校验制单人范围。 */
    public DocAccess assessCreatorOnly(Long createdBy) {
        Snap snap = snap();
        Long creatorDept = snap.memberDept().get(createdBy);
        if (!snap.document().allowsCreator(createdBy, creatorDept, snap.myMemberId(), snap.myDeptId())) {
            return DocAccess.HIDDEN;
        }
        return DocAccess.FULL;
    }

    public void assertDocumentMutable(Long createdBy, Collection<Long> warehouseIds) {
        DocAccess access = assessDocument(createdBy, warehouseIds);
        if (access == DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "单据不存在");
        }
        if (access == DocAccess.PARTIAL) {
            throw new BizException(ErrorCode.ERR_DOC_PARTIAL_PERM_READONLY);
        }
    }

    public void assertCanCreateDocument(Collection<Long> warehouseIds, Long handlerEmployeeId) {
        Snap snap = snap();
        if (!snap.document().allowsCreator(snap.myMemberId(), snap.myDeptId(), snap.myMemberId(), snap.myDeptId())) {
            throw forbidden("当前单据数据权限不允许新建单据");
        }
        boolean anyWarehouse = false;
        if (warehouseIds != null) {
            for (Long warehouseId : warehouseIds) {
                if (warehouseId == null) {
                    continue;
                }
                anyWarehouse = true;
                if (!snap.warehouse().allowsPlainId(warehouseId)) {
                    throw forbidden("无权使用该仓库");
                }
            }
        }
        if (!anyWarehouse) {
            throw forbidden("无权使用该仓库");
        }
        if (handlerEmployeeId != null
                && !snap.salesman().allowsSalesman(handlerEmployeeId, snap.empDept().get(handlerEmployeeId),
                snap.myEmployeeId(), snap.myDeptId())) {
            throw forbidden("无权指定该经手人");
        }
    }

    public void assertOpeningPostingUnrestricted() {
        Snap snap = snap();
        if (snap.warehouse().unrestricted()
                && snap.department().unrestricted()
                && snap.salesman().unrestricted()
                && snap.partner().unrestricted()) {
            return;
        }
        throw forbidden("数据权限不是全部范围，不能启用账套");
    }

    public List<Map<String, Object>> normalize(List<Map<String, Object>> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, Object>> cleaned = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            if (row == null) {
                continue;
            }
            String resource = String.valueOf(row.getOrDefault("resourceType", "")).trim().toUpperCase();
            String mode = String.valueOf(row.getOrDefault("scopeMode", "")).trim().toUpperCase();
            if (resource.isBlank()) {
                continue;
            }
            if (!MODES.containsKey(resource)) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的数据权限资源：" + resource);
            }
            if (!MODES.get(resource).contains(mode)) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, resource + " 不支持数据范围 " + mode);
            }
            if (!seen.add(resource)) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "数据权限资源重复：" + resource);
            }
            Set<Long> ids = "SPECIFIED".equals(mode) ? parseIds(row.get("targetIds"), null) : Set.of();
            assertTargetsExist(resource, ids);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("resourceType", resource);
            item.put("scopeMode", mode);
            item.put("targetIds", new ArrayList<>(ids));
            cleaned.add(item);
        }
        return cleaned;
    }

    public List<Map<String, Object>> toClientMaps(List<SysMemberDataScope> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMemberDataScope row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("resourceType", row.getResourceType());
            item.put("scopeMode", row.getScopeMode());
            item.put("targetIds", new ArrayList<>(parseIds(null, row.getTargetIdsJson())));
            out.add(item);
        }
        return out;
    }

    public List<Map<String, Object>> explainMember(Long memberId) {
        TenantContext ctx = TenantContextHolder.require();
        List<Long> roleIds = memberRoleMapper.selectList(new LambdaQueryWrapper<SysMemberRole>()
                        .eq(SysMemberRole::getBookId, ctx.bookId())
                        .eq(SysMemberRole::getMemberId, memberId))
                .stream().map(SysMemberRole::getRoleId).toList();
        boolean boss = !roleIds.isEmpty() && roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getBookId, ctx.bookId())
                        .in(SysRole::getId, roleIds))
                .stream().anyMatch(role -> "BOSS".equals(role.getRoleCode()));
        List<SysMemberDataScope> memberRows = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "MEMBER")
                .eq(SysMemberDataScope::getSubjectId, memberId));
        List<SysMemberDataScope> roleRows = roleIds.isEmpty() ? List.of() : dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "ROLE")
                .in(SysMemberDataScope::getSubjectId, roleIds));
        return describe(boss, memberRows, roleRows);
    }

    public List<Map<String, Object>> explainRole(Long roleId) {
        TenantContext ctx = TenantContextHolder.require();
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getBookId, ctx.bookId())
                .eq(SysRole::getId, roleId));
        boolean boss = role != null && "BOSS".equals(role.getRoleCode());
        List<SysMemberDataScope> roleRows = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "ROLE")
                .eq(SysMemberDataScope::getSubjectId, roleId));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String resource : RESOURCES) {
            ScopeDecision decision = boss
                    ? ScopeDecision.allowAll()
                    : decisionFor(resource, List.of(), roleRows);
            rows.add(clientDecision(resource, decision, boss ? "BOSS" : roleRows.stream().anyMatch(r -> resource.equals(r.getResourceType())) ? "ROLE" : "DEFAULT"));
        }
        return rows;
    }

    private List<Map<String, Object>> describe(boolean boss, List<SysMemberDataScope> memberRows, List<SysMemberDataScope> roleRows) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String resource : RESOURCES) {
            if (boss) {
                rows.add(clientDecision(resource, ScopeDecision.allowAll(), "BOSS"));
                continue;
            }
            boolean memberHit = memberRows.stream().anyMatch(row -> resource.equals(row.getResourceType()));
            boolean roleHit = roleRows.stream().anyMatch(row -> resource.equals(row.getResourceType()));
            String source = memberHit ? "MEMBER" : roleHit ? "ROLE" : "DEFAULT";
            rows.add(clientDecision(resource, decisionFor(resource, memberRows, roleRows), source));
        }
        return rows;
    }

    private Map<String, Object> clientDecision(String resource, ScopeDecision decision, String source) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("resourceType", resource);
        item.put("scopeMode", decision.scopeMode());
        item.put("targetIds", new ArrayList<>(decision.specified()));
        item.put("source", source);
        return item;
    }

    private Snap snap() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            Object cached = attrs.getAttribute(CACHE_KEY, RequestAttributes.SCOPE_REQUEST);
            if (cached instanceof Snap snap) {
                return snap;
            }
        }
        Snap loaded = loadSnap();
        if (attrs != null) {
            attrs.setAttribute(CACHE_KEY, loaded, RequestAttributes.SCOPE_REQUEST);
        }
        return loaded;
    }

    private Snap loadSnap() {
        TenantContext ctx = TenantContextHolder.require();
        List<MstEmployee> employees = employeeMapper.selectList(new LambdaQueryWrapper<MstEmployee>()
                .eq(MstEmployee::getBookId, ctx.bookId()));
        Map<Long, Long> empDept = new LinkedHashMap<>();
        for (MstEmployee employee : employees) {
            empDept.put(employee.getId(), employee.getDeptId());
        }
        SysTenantMember me = memberMapper.selectById(ctx.memberId());
        Long myEmployeeId = me == null ? null : me.getEmployeeId();
        Long myDeptId = myEmployeeId == null ? null : empDept.get(myEmployeeId);
        Map<Long, Long> memberDept = new LinkedHashMap<>();
        for (SysTenantMember member : memberMapper.selectList(new LambdaQueryWrapper<>())) {
            Long deptId = member.getEmployeeId() == null ? null : empDept.get(member.getEmployeeId());
            memberDept.put(member.getId(), deptId);
        }
        boolean filterDetails = false;
        SysBookOption option = optionMapper.selectOne(new LambdaQueryWrapper<SysBookOption>()
                .eq(SysBookOption::getBookId, ctx.bookId())
                .eq(SysBookOption::getOptionKey, PARTIAL_OPTION)
                .last("LIMIT 1"));
        if (option != null && "FILTER_DETAILS".equalsIgnoreCase(option.getOptionValue())) {
            filterDetails = true;
        }
        if (ctx.roleCodes() != null && ctx.roleCodes().contains("BOSS")) {
            return new Snap(ScopeDecision.allowAll(), ScopeDecision.allowAll(), ScopeDecision.allowAll(),
                    ScopeDecision.allowAll(), ScopeDecision.allowAll(), ctx.memberId(), myEmployeeId, myDeptId,
                    empDept, memberDept, filterDetails);
        }
        List<Long> roleIds = memberRoleMapper.selectList(new LambdaQueryWrapper<SysMemberRole>()
                        .eq(SysMemberRole::getBookId, ctx.bookId())
                        .eq(SysMemberRole::getMemberId, ctx.memberId()))
                .stream().map(SysMemberRole::getRoleId).toList();
        List<SysMemberDataScope> memberRows = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "MEMBER")
                .eq(SysMemberDataScope::getSubjectId, ctx.memberId()));
        List<SysMemberDataScope> roleRows = roleIds.isEmpty() ? List.of() : dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "ROLE")
                .in(SysMemberDataScope::getSubjectId, roleIds));
        return new Snap(
                decisionFor("WAREHOUSE", memberRows, roleRows),
                decisionFor("DEPARTMENT", memberRows, roleRows),
                decisionFor("SALESMAN", memberRows, roleRows),
                decisionFor("PARTNER", memberRows, roleRows),
                decisionFor("DOCUMENT", memberRows, roleRows),
                ctx.memberId(), myEmployeeId, myDeptId, empDept, memberDept, filterDetails
        );
    }

    private ScopeDecision decisionFor(String resource, List<SysMemberDataScope> memberRows, List<SysMemberDataScope> roleRows) {
        List<SysMemberDataScope> mine = memberRows.stream().filter(row -> resource.equals(row.getResourceType())).toList();
        if (!mine.isEmpty()) {
            SysMemberDataScope row = mine.get(0);
            return ScopeDecision.fromMode(row.getScopeMode(), parseIds(null, row.getTargetIdsJson()));
        }
        List<ScopeDecision> parts = new ArrayList<>();
        for (SysMemberDataScope row : roleRows) {
            if (resource.equals(row.getResourceType())) {
                parts.add(ScopeDecision.fromMode(row.getScopeMode(), parseIds(null, row.getTargetIdsJson())));
            }
        }
        return ScopeDecision.merge(parts);
    }

    private void assertTargetsExist(String resource, Set<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }
        TenantContext ctx = TenantContextHolder.require();
        Long found = switch (resource) {
            case "WAREHOUSE" -> warehouseMapper.selectCount(new LambdaQueryWrapper<MstWarehouse>()
                    .eq(MstWarehouse::getBookId, ctx.bookId())
                    .in(MstWarehouse::getId, ids));
            case "DEPARTMENT" -> departmentMapper.selectCount(new LambdaQueryWrapper<MstDepartment>()
                    .eq(MstDepartment::getBookId, ctx.bookId())
                    .in(MstDepartment::getId, ids));
            case "SALESMAN" -> employeeMapper.selectCount(new LambdaQueryWrapper<MstEmployee>()
                    .eq(MstEmployee::getBookId, ctx.bookId())
                    .in(MstEmployee::getId, ids));
            case "PARTNER" -> partnerMapper.selectCount(new LambdaQueryWrapper<MstPartner>()
                    .eq(MstPartner::getBookId, ctx.bookId())
                    .in(MstPartner::getId, ids));
            case "DOCUMENT" -> memberMapper.selectCount(new LambdaQueryWrapper<SysTenantMember>()
                    .eq(SysTenantMember::getTenantId, ctx.tenantId())
                    .in(SysTenantMember::getId, ids));
            default -> 0L;
        };
        if (found == null || found != ids.size()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "数据权限包含当前账套中不存在的目标");
        }
    }

    private MstEmployee findEmployee(Long employeeId) {
        TenantContext ctx = TenantContextHolder.require();
        return employeeMapper.selectOne(new LambdaQueryWrapper<MstEmployee>()
                .eq(MstEmployee::getBookId, ctx.bookId())
                .eq(MstEmployee::getId, employeeId));
    }

    private MstPartner findPartner(Long partnerId) {
        if (partnerId == null) {
            return null;
        }
        TenantContext ctx = TenantContextHolder.require();
        return partnerMapper.selectOne(new LambdaQueryWrapper<MstPartner>()
                .eq(MstPartner::getBookId, ctx.bookId())
                .eq(MstPartner::getId, partnerId));
    }

    private Set<Long> parseIds(Object targetIds, String json) {
        Set<Long> ids = new LinkedHashSet<>();
        if (targetIds instanceof Collection<?> values) {
            for (Object value : values) {
                Long id = toLong(value);
                if (id != null) {
                    ids.add(id);
                }
            }
            return ids;
        }
        if (json == null || json.isBlank()) {
            return ids;
        }
        JsonNode node = objectMapper.readTree(json);
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                if (item.isNumber()) {
                    ids.add(item.asLong());
                } else if (item.isTextual()) {
                    Long id = toLong(item.asText());
                    if (id != null) {
                        ids.add(id);
                    }
                }
            }
        }
        return ids;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "数据权限目标必须是数字编号");
        }
    }

    private BizException forbidden(String message) {
        return new BizException(ErrorCode.AUTH_FORBIDDEN, message);
    }

    private record Snap(
            ScopeDecision warehouse,
            ScopeDecision department,
            ScopeDecision salesman,
            ScopeDecision partner,
            ScopeDecision document,
            Long myMemberId,
            Long myEmployeeId,
            Long myDeptId,
            Map<Long, Long> empDept,
            Map<Long, Long> memberDept,
            boolean filterDetails
    ) {
    }
}
