package com.shengyitong.erp.purchase.service;

import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.mapper.MstPartnerMapper;
import com.shengyitong.erp.platform.service.DataScopeService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Component
public class PurchaseAccess {

    private final DataScopeService dataScopeService;
    private final MstPartnerMapper partnerMapper;

    public PurchaseAccess(DataScopeService dataScopeService, MstPartnerMapper partnerMapper) {
        this.dataScopeService = dataScopeService;
        this.partnerMapper = partnerMapper;
    }

    public boolean listUnrestricted() {
        return dataScopeService.documentsOpen() && dataScopeService.partnerDataUnrestricted();
    }

    public DataScopeService.DocAccess access(Long createdBy, Collection<Long> warehouseIds, Long partnerId) {
        MstPartner partner = partnerId == null ? null : partnerMapper.selectById(partnerId);
        if (partner == null || !dataScopeService.partnerVisible(partner.getId(), partner.getDeptId(), partner.getSalesmanId())) {
            return DataScopeService.DocAccess.HIDDEN;
        }
        if (warehouseIds == null || warehouseIds.stream().allMatch(id -> id == null)) {
            return dataScopeService.assessCreatorOnly(createdBy);
        }
        return dataScopeService.assessDocument(createdBy, warehouseIds);
    }

    public void assertMutable(Long createdBy, Collection<Long> warehouseIds, Long partnerId) {
        DataScopeService.DocAccess access = access(createdBy, warehouseIds, partnerId);
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "单据不存在");
        }
        if (access == DataScopeService.DocAccess.PARTIAL) {
            throw new BizException(ErrorCode.ERR_DOC_PARTIAL_PERM_READONLY);
        }
    }

    public void assertCanCreate(Collection<Long> warehouseIds, Long handlerId, Long partnerId) {
        dataScopeService.assertPartnerAccessible(partnerId);
        dataScopeService.assertCanCreateDocument(warehouseIds, handlerId);
        if (handlerId != null) {
            dataScopeService.assertEmployeeAccessible(handlerId);
        }
    }

    /** 直运采购不使用仓库，只校验制单人范围和供应商范围。 */
    public void assertCanCreateWithoutWarehouse(Long partnerId, Long handlerId) {
        dataScopeService.assertPartnerAccessible(partnerId);
        if (dataScopeService.assessCreatorOnly(TenantContextHolder.require().memberId()) == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "当前数据权限不允许新建这张采购订单");
        }
        if (handlerId != null) {
            dataScopeService.assertEmployeeAccessible(handlerId);
        }
    }

    /** 付款单没有仓库，只校验制单人范围和供应商范围。 */
    public void assertCanCreatePayment(Long partnerId) {
        dataScopeService.assertPartnerAccessible(partnerId);
        if (dataScopeService.assessCreatorOnly(TenantContextHolder.require().memberId()) == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "当前单据数据权限不允许新建付款单");
        }
    }

    public static <T> PageResult<T> manualPage(List<T> all, long page, long size) {
        long p = Math.max(page, 1);
        long s = Math.min(Math.max(size, 1), 200);
        int from = (int) Math.min((p - 1) * s, all.size());
        int to = (int) Math.min(from + s, all.size());
        return new PageResult<>(new ArrayList<>(all.subList(from, to)), all.size(), p, s);
    }
}
