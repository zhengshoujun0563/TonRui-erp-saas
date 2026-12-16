package com.shengyitong.erp;

import com.shengyitong.erp.platform.service.ScopeDecision;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataScopeDecisionTest {

    @Test
    void unconfiguredRolesStayOpen() {
        ScopeDecision merged = ScopeDecision.merge(List.of());
        assertTrue(merged.unrestricted());
        assertTrue(merged.allowsPlainId(9L));
    }

    @Test
    void unknownModeDeniesInsteadOfOpening() {
        ScopeDecision decision = ScopeDecision.fromMode("WHATEVER", Set.of(1L));
        assertFalse(decision.unrestricted());
        assertFalse(decision.allowsPlainId(1L));
        assertFalse(decision.allowsDepartment(1L, 1L));
        assertFalse(decision.allowsCreator(1L, 1L, 1L, 1L));
    }

    @Test
    void roleUnionKeepsTheWiderGrant() {
        ScopeDecision merged = ScopeDecision.merge(List.of(
                ScopeDecision.fromMode("SELF_ONLY", Set.of()),
                ScopeDecision.fromMode("SPECIFIED", Set.of(8L, 9L))
        ));
        assertEquals("UNION", merged.scopeMode());
        assertTrue(merged.allowsSalesman(3L, 1L, 3L, 1L));
        assertTrue(merged.allowsSalesman(8L, 2L, 3L, 1L));
        assertFalse(merged.allowsSalesman(4L, 2L, 3L, 1L));
    }

    @Test
    void anyAllRoleOpensTheResource() {
        ScopeDecision merged = ScopeDecision.merge(List.of(
                ScopeDecision.fromMode("SPECIFIED", Set.of(1L)),
                ScopeDecision.fromMode("ALL", Set.of())
        ));
        assertTrue(merged.unrestricted());
    }

    @Test
    void emptySpecifiedDoesNotFallOpen() {
        ScopeDecision decision = ScopeDecision.fromMode("SPECIFIED", Set.of());
        assertFalse(decision.allowsPlainId(1L));
        assertEquals("SPECIFIED", decision.scopeMode());
    }

    @Test
    void selfAndDeptDoNotGrantWarehouses() {
        ScopeDecision self = ScopeDecision.fromMode("SELF_ONLY", Set.of());
        assertFalse(self.allowsPlainId(1L));
        assertTrue(self.allowsCreator(7L, 2L, 7L, 2L));
        assertFalse(self.allowsCreator(8L, 2L, 7L, 2L));

        ScopeDecision dept = ScopeDecision.fromMode("DEPT_ONLY", Set.of());
        assertTrue(dept.allowsDepartment(2L, 2L));
        assertFalse(dept.allowsDepartment(3L, 2L));
        assertTrue(dept.allowsSalesman(5L, 2L, 7L, 2L));
        assertFalse(dept.allowsSalesman(5L, 9L, 7L, 2L));
        assertFalse(dept.allowsPartner(null, 9L, 7L, 7L, 2L));
        assertTrue(dept.allowsPartner(null, 2L, 5L, 7L, 2L));
    }

    @Test
    void partnerSelfRequiresTheSalesmanToBeMe() {
        ScopeDecision self = ScopeDecision.fromMode("SELF_ONLY", Set.of());
        assertTrue(self.allowsPartner(null, 2L, 7L, 7L, 2L));
        assertFalse(self.allowsPartner(null, 2L, 8L, 7L, 2L));
        assertFalse(self.allowsPartner(null, 2L, null, 7L, 2L));
    }
}
