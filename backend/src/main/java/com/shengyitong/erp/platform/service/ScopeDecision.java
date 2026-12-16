package com.shengyitong.erp.platform.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 单个资源维度上的有效数据范围。
 * 未配置任何规则时由调用方传入空列表，合并结果为全部。
 * 多角色取并集（放宽）；未知模式由 {@link #fromMode} 收成拒绝，不能放行。
 */
public final class ScopeDecision {

    private final boolean unrestricted;
    private final boolean self;
    private final boolean dept;
    private final Set<Long> specified;

    private ScopeDecision(boolean unrestricted, boolean self, boolean dept, Set<Long> specified) {
        this.unrestricted = unrestricted;
        this.self = self;
        this.dept = dept;
        this.specified = specified;
    }

    public static ScopeDecision allowAll() {
        return new ScopeDecision(true, false, false, Set.of());
    }

    public static ScopeDecision denyAll() {
        return new ScopeDecision(false, false, false, Set.of());
    }

    public static ScopeDecision fromMode(String mode, Collection<Long> ids) {
        String normalized = mode == null ? "" : mode.trim().toUpperCase();
        Set<Long> clean = ids == null ? Set.of() : Set.copyOf(ids);
        return switch (normalized) {
            case "ALL" -> allowAll();
            case "SELF_ONLY" -> new ScopeDecision(false, true, false, Set.of());
            case "DEPT_ONLY" -> new ScopeDecision(false, false, true, Set.of());
            case "SPECIFIED" -> new ScopeDecision(false, false, false, clean);
            default -> denyAll();
        };
    }

    public static ScopeDecision merge(List<ScopeDecision> parts) {
        if (parts == null || parts.isEmpty()) {
            return allowAll();
        }
        boolean self = false;
        boolean dept = false;
        Set<Long> ids = new LinkedHashSet<>();
        for (ScopeDecision part : parts) {
            if (part.unrestricted) {
                return allowAll();
            }
            self = self || part.self;
            dept = dept || part.dept;
            ids.addAll(part.specified);
        }
        return new ScopeDecision(false, self, dept, Set.copyOf(ids));
    }

    public boolean unrestricted() {
        return unrestricted;
    }

    public boolean self() {
        return self;
    }

    public boolean dept() {
        return dept;
    }

    public Set<Long> specified() {
        return specified;
    }

    public String scopeMode() {
        if (unrestricted) {
            return "ALL";
        }
        int kinds = (self ? 1 : 0) + (dept ? 1 : 0) + (specified.isEmpty() ? 0 : 1);
        if (kinds > 1) {
            return "UNION";
        }
        if (self) {
            return "SELF_ONLY";
        }
        if (dept) {
            return "DEPT_ONLY";
        }
        return "SPECIFIED";
    }

    public boolean allowsPlainId(Long id) {
        if (unrestricted) {
            return true;
        }
        return id != null && specified.contains(id);
    }

    public boolean allowsDepartment(Long deptId, Long myDeptId) {
        if (unrestricted) {
            return true;
        }
        if (deptId == null) {
            return false;
        }
        if (specified.contains(deptId)) {
            return true;
        }
        return (self || dept) && myDeptId != null && myDeptId.equals(deptId);
    }

    public boolean allowsSalesman(Long employeeId, Long employeeDeptId, Long myEmployeeId, Long myDeptId) {
        if (unrestricted) {
            return true;
        }
        if (employeeId == null) {
            return false;
        }
        if (specified.contains(employeeId)) {
            return true;
        }
        if (self && myEmployeeId != null && myEmployeeId.equals(employeeId)) {
            return true;
        }
        return dept && myDeptId != null && myDeptId.equals(employeeDeptId);
    }

    public boolean allowsPartner(Long partnerId, Long partnerDeptId, Long salesmanId, Long myEmployeeId, Long myDeptId) {
        if (unrestricted) {
            return true;
        }
        if (partnerId != null && specified.contains(partnerId)) {
            return true;
        }
        if (self && myEmployeeId != null && myEmployeeId.equals(salesmanId)) {
            return true;
        }
        return dept && myDeptId != null && myDeptId.equals(partnerDeptId);
    }

    public boolean allowsCreator(Long createdBy, Long creatorDeptId, Long myMemberId, Long myDeptId) {
        if (unrestricted) {
            return true;
        }
        if (createdBy == null) {
            return false;
        }
        if (specified.contains(createdBy)) {
            return true;
        }
        if (self && myMemberId != null && myMemberId.equals(createdBy)) {
            return true;
        }
        return dept && myDeptId != null && myDeptId.equals(creatorDeptId);
    }
}
