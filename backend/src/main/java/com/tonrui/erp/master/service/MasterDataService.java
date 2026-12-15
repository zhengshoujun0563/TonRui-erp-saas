package com.tonrui.erp.master.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.config.TenantBootstrapHook;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.master.entity.*;
import com.tonrui.erp.master.mapper.*;
import com.tonrui.erp.system.service.CodeGeneratorService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MasterDataService implements TenantBootstrapHook {

    private final MstSkuMapper skuMapper;
    private final MstWarehouseMapper warehouseMapper;
    private final MstUnitMapper unitMapper;
    private final MstSkuCategoryMapper categoryMapper;
    private final MstDepartmentMapper departmentMapper;
    private final MstEmployeeMapper employeeMapper;
    private final MstPartnerMapper partnerMapper;
    private final MstSettlementMethodMapper settlementMethodMapper;
    private final MstAccountMapper accountMapper;
    private final CodeGeneratorService codeGeneratorService;
    private final AuditLogService auditLogService;

    public MasterDataService(MstSkuMapper skuMapper,
                             MstWarehouseMapper warehouseMapper,
                             MstUnitMapper unitMapper,
                             MstSkuCategoryMapper categoryMapper,
                             MstDepartmentMapper departmentMapper,
                             MstEmployeeMapper employeeMapper,
                             MstPartnerMapper partnerMapper,
                             MstSettlementMethodMapper settlementMethodMapper,
                             MstAccountMapper accountMapper,
                             CodeGeneratorService codeGeneratorService,
                             AuditLogService auditLogService) {
        this.skuMapper = skuMapper;
        this.warehouseMapper = warehouseMapper;
        this.unitMapper = unitMapper;
        this.categoryMapper = categoryMapper;
        this.departmentMapper = departmentMapper;
        this.employeeMapper = employeeMapper;
        this.partnerMapper = partnerMapper;
        this.settlementMethodMapper = settlementMethodMapper;
        this.accountMapper = accountMapper;
        this.codeGeneratorService = codeGeneratorService;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional
    public void onTenantBookCreated(Long tenantId, Long bookId, Long ownerMemberId, String ownerName) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        // 1) 默认仓库
        if (warehouseMapper.selectCount(new LambdaQueryWrapper<MstWarehouse>().eq(MstWarehouse::getBookId, bookId)) == 0) {
            MstWarehouse wh = new MstWarehouse();
            wh.setTenantId(tenantId);
            wh.setBookId(bookId);
            wh.setWarehouseCode("WH01");
            wh.setWarehouseName("默认总仓");
            wh.setIsDefault(true);
            wh.setStatus("ENABLED");
            wh.setVersion(0);
            wh.setCreatedAt(now);
            wh.setUpdatedAt(now);
            warehouseMapper.insert(wh);
        }

        // 2) 常用计量单位
        if (unitMapper.selectCount(new LambdaQueryWrapper<MstUnit>().eq(MstUnit::getBookId, bookId)) == 0) {
            for (String uName : List.of("件", "箱", "袋", "瓶", "公斤")) {
                MstUnit u = new MstUnit();
                u.setTenantId(tenantId);
                u.setBookId(bookId);
                u.setUnitName(uName);
                u.setDecimalScale("公斤".equals(uName) ? 4 : 0);
                u.setStatus("ENABLED");
                u.setVersion(0);
                u.setCreatedAt(now);
                u.setUpdatedAt(now);
                unitMapper.insert(u);
            }
        }

        // 3) 默认商品分类
        if (categoryMapper.selectCount(new LambdaQueryWrapper<MstSkuCategory>().eq(MstSkuCategory::getBookId, bookId)) == 0) {
            MstSkuCategory cat = new MstSkuCategory();
            cat.setTenantId(tenantId);
            cat.setBookId(bookId);
            cat.setParentId(0L);
            cat.setCategoryCode("CAT01");
            cat.setCategoryName("通用商品");
            cat.setSortOrder(1);
            cat.setStatus("ENABLED");
            cat.setVersion(0);
            cat.setCreatedAt(now);
            cat.setUpdatedAt(now);
            categoryMapper.insert(cat);
        }

        // 4) 默认部门与老板员工档案
        Long deptId = null;
        if (departmentMapper.selectCount(new LambdaQueryWrapper<MstDepartment>().eq(MstDepartment::getBookId, bookId)) == 0) {
            MstDepartment dept = new MstDepartment();
            dept.setTenantId(tenantId);
            dept.setBookId(bookId);
            dept.setParentId(0L);
            dept.setDeptCode("DEPT01");
            dept.setDeptName("总经办");
            dept.setStatus("ENABLED");
            dept.setVersion(0);
            dept.setCreatedBy(ownerMemberId);
            dept.setCreatedAt(now);
            dept.setUpdatedAt(now);
            departmentMapper.insert(dept);
            deptId = dept.getId();
        } else {
            MstDepartment first = departmentMapper.selectOne(new LambdaQueryWrapper<MstDepartment>()
                    .eq(MstDepartment::getBookId, bookId).last("LIMIT 1"));
            if (first != null) deptId = first.getId();
        }

        if (deptId != null && employeeMapper.selectCount(new LambdaQueryWrapper<MstEmployee>().eq(MstEmployee::getBookId, bookId)) == 0) {
            MstEmployee emp = new MstEmployee();
            emp.setTenantId(tenantId);
            emp.setBookId(bookId);
            emp.setEmpCode("EMP001");
            emp.setEmpName(ownerName == null || ownerName.isBlank() ? "管理员" : ownerName);
            emp.setDeptId(deptId);
            emp.setIsSalesman(true);
            emp.setStatus("ENABLED");
            emp.setVersion(0);
            emp.setCreatedBy(ownerMemberId);
            emp.setCreatedAt(now);
            emp.setUpdatedAt(now);
            employeeMapper.insert(emp);
        }

        // 5) 结算方式
        if (settlementMethodMapper.selectCount(new LambdaQueryWrapper<MstSettlementMethod>().eq(MstSettlementMethod::getBookId, bookId)) == 0) {
            String[][] methods = {{"CASH", "现金"}, {"BANK", "银行转账"}, {"WECHAT", "微信支付"}, {"ALIPAY", "支付宝"}};
            for (String[] m : methods) {
                MstSettlementMethod sm = new MstSettlementMethod();
                sm.setTenantId(tenantId);
                sm.setBookId(bookId);
                sm.setMethodCode(m[0]);
                sm.setMethodName(m[1]);
                sm.setStatus("ENABLED");
                sm.setVersion(0);
                sm.setCreatedAt(now);
                sm.setUpdatedAt(now);
                settlementMethodMapper.insert(sm);
            }
        }

        // 6) 默认结算账户
        if (accountMapper.selectCount(new LambdaQueryWrapper<MstAccount>().eq(MstAccount::getBookId, bookId)) == 0) {
            MstAccount cash = new MstAccount();
            cash.setTenantId(tenantId);
            cash.setBookId(bookId);
            cash.setAccountCode("ACC-CASH");
            cash.setAccountName("库存现金");
            cash.setAccountType("CASH");
            cash.setStatus("ENABLED");
            cash.setVersion(0);
            cash.setCreatedBy(ownerMemberId);
            cash.setCreatedAt(now);
            cash.setUpdatedAt(now);
            accountMapper.insert(cash);

            MstAccount bank = new MstAccount();
            bank.setTenantId(tenantId);
            bank.setBookId(bookId);
            bank.setAccountCode("ACC-BANK");
            bank.setAccountName("基本对公户");
            bank.setAccountType("BANK");
            bank.setBankName("招商银行");
            bank.setStatus("ENABLED");
            bank.setVersion(0);
            bank.setCreatedBy(ownerMemberId);
            bank.setCreatedAt(now);
            bank.setUpdatedAt(now);
            accountMapper.insert(bank);
        }
    }

    // ==================== 商品档案 (SKU) ====================

    public PageResult<MstSku> pageSkus(long page, long size, String keyword, Long categoryId, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstSku> qw = new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstSku::getSkuCode, keyword)
                    .or().like(MstSku::getSkuName, keyword)
                    .or().like(MstSku::getBarcode, keyword));
        }
        if (categoryId != null) {
            qw.eq(MstSku::getCategoryId, categoryId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(MstSku::getStatus, status);
        }
        qw.orderByDesc(MstSku::getId);

        Page<MstSku> result = skuMapper.selectPage(new Page<>(page, size), qw);
        List<MstSku> masked = result.getRecords().stream().map(s -> applySkuMask(s, ctx)).toList();
        return new PageResult<>(masked, result.getTotal(), page, size);
    }

    public MstSku getSkuById(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        MstSku sku = skuMapper.selectOne(new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId())
                .eq(MstSku::getId, id));
        if (sku == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "商品不存在");
        }
        return applySkuMask(sku, ctx);
    }

    @Transactional
    public MstSku createSku(String skuCode, String skuName, String spec, String barcode,
                            Long categoryId, Long baseUnitId, BigDecimal refPurchasePrice,
                            BigDecimal refSalePrice, BigDecimal taxRate) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        MstSku sku = new MstSku();
        sku.setTenantId(ctx.tenantId());
        sku.setBookId(ctx.bookId());
        sku.setSkuCode(skuCode != null && !skuCode.isBlank()
                ? skuCode.trim()
                : codeGeneratorService.nextCode("MASTER", "SKU", LocalDate.now(ZoneOffset.UTC)));
        sku.setSkuName(skuName.trim());
        sku.setSpec(spec == null ? "" : spec.trim());
        sku.setBarcode(barcode != null && !barcode.isBlank() ? barcode.trim() : null);
        sku.setCategoryId(categoryId);
        sku.setBaseUnitId(baseUnitId);
        sku.setRefPurchasePrice(scalePrice(refPurchasePrice));
        sku.setRefSalePrice(scalePrice(refSalePrice));
        sku.setWholesalePrice(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
        sku.setTaxRate(taxRate == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP) : taxRate.setScale(6, RoundingMode.HALF_UP));
        sku.setStatus("ENABLED");
        sku.setVersion(0);
        sku.setCreatedAt(now);
        sku.setUpdatedAt(now);
        try {
            skuMapper.insert(sku);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "商品编码或条码已存在");
        }

        auditLogService.append("MASTER", "CREATE", "SKU", sku.getId(), sku.getSkuCode(), null, sku);
        return applySkuMask(sku, ctx);
    }

    @Transactional
    public MstSku updateSku(Long id, String skuName, String spec, String barcode,
                            Long categoryId, Long baseUnitId, BigDecimal refPurchasePrice,
                            BigDecimal refSalePrice, BigDecimal taxRate, Integer version) {
        TenantContext ctx = TenantContextHolder.require();
        MstSku existing = skuMapper.selectOne(new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId())
                .eq(MstSku::getId, id));
        if (existing == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "商品不存在");
        }
        if (version != null && !version.equals(existing.getVersion())) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }

        existing.setSkuName(skuName.trim());
        existing.setSpec(spec == null ? "" : spec.trim());
        existing.setBarcode(barcode != null && !barcode.isBlank() ? barcode.trim() : null);
        existing.setCategoryId(categoryId);
        existing.setBaseUnitId(baseUnitId);
        if (refPurchasePrice != null && ctx.canViewPurchasePrice()) {
            existing.setRefPurchasePrice(scalePrice(refPurchasePrice));
        }
        if (refSalePrice != null) {
            existing.setRefSalePrice(scalePrice(refSalePrice));
        }
        if (taxRate != null) {
            existing.setTaxRate(taxRate.setScale(6, RoundingMode.HALF_UP));
        }
        existing.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));

        int updated;
        try {
            updated = skuMapper.updateById(existing);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "商品条码已被占用");
        }
        if (updated == 0) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }
        auditLogService.append("MASTER", "UPDATE", "SKU", existing.getId(), existing.getSkuCode(), null, existing);
        return applySkuMask(existing, ctx);
    }

    @Transactional
    public void disableSku(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        MstSku existing = skuMapper.selectOne(new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId())
                .eq(MstSku::getId, id));
        if (existing == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "商品不存在");
        }
        existing.setStatus("DISABLED");
        existing.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        skuMapper.updateById(existing);
        auditLogService.append("MASTER", "DISABLE", "SKU", existing.getId(), existing.getSkuCode(), null, existing);
    }

    // ==================== 往来单位（客户 / 供应商 / 兼任） ====================

    public PageResult<MstPartner> pagePartners(long page, long size, String role, String keyword, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstPartner> qw = new LambdaQueryWrapper<MstPartner>()
                .eq(MstPartner::getBookId, ctx.bookId());
        if (role != null && !role.isBlank()) {
            if ("CUSTOMER".equals(role)) {
                qw.in(MstPartner::getPartnerRole, List.of("CUSTOMER", "BOTH"));
            } else if ("SUPPLIER".equals(role)) {
                qw.in(MstPartner::getPartnerRole, List.of("SUPPLIER", "BOTH"));
            } else {
                qw.eq(MstPartner::getPartnerRole, role);
            }
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstPartner::getPartnerCode, keyword)
                    .or().like(MstPartner::getPartnerName, keyword)
                    .or().like(MstPartner::getContactName, keyword));
        }
        if (status != null && !status.isBlank()) {
            qw.eq(MstPartner::getStatus, status);
        }
        qw.orderByDesc(MstPartner::getId);
        Page<MstPartner> p = partnerMapper.selectPage(new Page<>(page, size), qw);
        List<MstPartner> masked = p.getRecords().stream().map(item -> applyPartnerMask(item, ctx)).toList();
        return new PageResult<>(masked, p.getTotal(), page, size);
    }

    @Transactional
    public MstPartner createPartner(String partnerCode, String partnerName, String partnerRole,
                                    String contactName, String contactMobile, String address,
                                    Long deptId, Long salesmanId, String customerLevelEnum,
                                    String paymentTermEnum, BigDecimal creditLimit, String taxNo, String remark) {
        TenantContext ctx = TenantContextHolder.require();
        String role = partnerRole == null ? "CUSTOMER" : partnerRole.trim().toUpperCase();
        if (!List.of("CUSTOMER", "SUPPLIER", "BOTH").contains(role)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "往来单位角色仅支持 CUSTOMER / SUPPLIER / BOTH");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String targetCode = "SUPPLIER".equals(role) ? "SUPPLIER" : "CUSTOMER";

        MstPartner p = new MstPartner();
        p.setTenantId(ctx.tenantId());
        p.setBookId(ctx.bookId());
        p.setPartnerCode(partnerCode != null && !partnerCode.isBlank()
                ? partnerCode.trim()
                : codeGeneratorService.nextCode("MASTER", targetCode, LocalDate.now(ZoneOffset.UTC)));
        p.setPartnerName(partnerName.trim());
        p.setPartnerRole(role);
        p.setContactName(trimOrNull(contactName));
        p.setContactMobile(trimOrNull(contactMobile));
        p.setAddress(trimOrNull(address));
        p.setDeptId(deptId);
        p.setSalesmanId(salesmanId);
        p.setCustomerLevelEnum(trimOrNull(customerLevelEnum));
        p.setPaymentTermEnum(trimOrNull(paymentTermEnum));
        p.setCreditLimit(creditLimit == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : creditLimit.setScale(2, RoundingMode.HALF_UP));
        p.setTaxNo(trimOrNull(taxNo));
        p.setRemark(trimOrNull(remark));
        p.setStatus("ENABLED");
        p.setVersion(0);
        p.setCreatedBy(ctx.memberId());
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        try {
            partnerMapper.insert(p);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "往来单位编码或名称已存在");
        }
        auditLogService.append("MASTER", "CREATE", "PARTNER", p.getId(), p.getPartnerCode(), null, p);
        return applyPartnerMask(p, ctx);
    }

    @Transactional
    public MstPartner updatePartner(Long id, String partnerName, String partnerRole,
                                    String contactName, String contactMobile, String address,
                                    Long deptId, Long salesmanId, String customerLevelEnum,
                                    String paymentTermEnum, BigDecimal creditLimit, String taxNo, String remark,
                                    Integer version) {
        TenantContext ctx = TenantContextHolder.require();
        MstPartner p = partnerMapper.selectOne(new LambdaQueryWrapper<MstPartner>()
                .eq(MstPartner::getBookId, ctx.bookId())
                .eq(MstPartner::getId, id));
        if (p == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "往来单位不存在");
        }
        if (version != null && !version.equals(p.getVersion())) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }
        if (partnerName != null && !partnerName.isBlank()) p.setPartnerName(partnerName.trim());
        if (partnerRole != null && !partnerRole.isBlank()) p.setPartnerRole(partnerRole.trim().toUpperCase());
        p.setContactName(trimOrNull(contactName));
        if (ctx.canViewContactMobile() && contactMobile != null) {
            p.setContactMobile(trimOrNull(contactMobile));
        }
        p.setAddress(trimOrNull(address));
        p.setDeptId(deptId);
        p.setSalesmanId(salesmanId);
        p.setCustomerLevelEnum(trimOrNull(customerLevelEnum));
        p.setPaymentTermEnum(trimOrNull(paymentTermEnum));
        if (creditLimit != null) p.setCreditLimit(creditLimit.setScale(2, RoundingMode.HALF_UP));
        p.setTaxNo(trimOrNull(taxNo));
        p.setRemark(trimOrNull(remark));
        p.setUpdatedBy(ctx.memberId());
        p.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        int updated;
        try {
            updated = partnerMapper.updateById(p);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "往来单位名称已存在");
        }
        if (updated == 0) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }
        auditLogService.append("MASTER", "UPDATE", "PARTNER", p.getId(), p.getPartnerCode(), null, p);
        return applyPartnerMask(p, ctx);
    }

    @Transactional
    public void togglePartnerStatus(Long id, boolean enable) {
        TenantContext ctx = TenantContextHolder.require();
        MstPartner p = partnerMapper.selectOne(new LambdaQueryWrapper<MstPartner>()
                .eq(MstPartner::getBookId, ctx.bookId())
                .eq(MstPartner::getId, id));
        if (p == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "往来单位不存在");
        }
        p.setStatus(enable ? "ENABLED" : "DISABLED");
        p.setUpdatedBy(ctx.memberId());
        p.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        partnerMapper.updateById(p);
        auditLogService.append("MASTER", enable ? "ENABLE" : "DISABLE", "PARTNER", p.getId(), p.getPartnerCode(), null, p);
    }

    // ==================== 仓库 / 计量单位 / 商品分类 ====================

    public List<MstWarehouse> listWarehouses(boolean includeDisabled) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstWarehouse> qw = new LambdaQueryWrapper<MstWarehouse>()
                .eq(MstWarehouse::getBookId, ctx.bookId());
        if (!includeDisabled) {
            qw.eq(MstWarehouse::getStatus, "ENABLED");
        }
        return warehouseMapper.selectList(qw.orderByAsc(MstWarehouse::getId));
    }

    @Transactional
    public MstWarehouse createWarehouse(String warehouseCode, String warehouseName, String address, Boolean isDefault) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstWarehouse wh = new MstWarehouse();
        wh.setTenantId(ctx.tenantId());
        wh.setBookId(ctx.bookId());
        wh.setWarehouseCode(warehouseCode.trim().toUpperCase());
        wh.setWarehouseName(warehouseName.trim());
        wh.setAddress(trimOrNull(address));
        wh.setIsDefault(Boolean.TRUE.equals(isDefault));
        wh.setStatus("ENABLED");
        wh.setVersion(0);
        wh.setCreatedAt(now);
        wh.setUpdatedAt(now);
        try {
            warehouseMapper.insert(wh);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "仓库编码已存在");
        }
        auditLogService.append("MASTER", "CREATE", "WAREHOUSE", wh.getId(), wh.getWarehouseCode(), null, wh);
        return wh;
    }

    @Transactional
    public MstWarehouse updateWarehouse(Long id, String warehouseName, String address, String status) {
        TenantContext ctx = TenantContextHolder.require();
        MstWarehouse wh = warehouseMapper.selectOne(new LambdaQueryWrapper<MstWarehouse>()
                .eq(MstWarehouse::getBookId, ctx.bookId()).eq(MstWarehouse::getId, id));
        if (wh == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "仓库不存在");
        if (warehouseName != null && !warehouseName.isBlank()) wh.setWarehouseName(warehouseName.trim());
        wh.setAddress(trimOrNull(address));
        if (status != null && !status.isBlank()) wh.setStatus(status);
        wh.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        warehouseMapper.updateById(wh);
        auditLogService.append("MASTER", "UPDATE", "WAREHOUSE", wh.getId(), wh.getWarehouseCode(), null, wh);
        return wh;
    }

    public List<MstUnit> listUnits(boolean includeDisabled) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstUnit> qw = new LambdaQueryWrapper<MstUnit>()
                .eq(MstUnit::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstUnit::getStatus, "ENABLED");
        return unitMapper.selectList(qw.orderByAsc(MstUnit::getId));
    }

    @Transactional
    public MstUnit createUnit(String unitName, Integer decimalScale) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstUnit u = new MstUnit();
        u.setTenantId(ctx.tenantId());
        u.setBookId(ctx.bookId());
        u.setUnitName(unitName.trim());
        u.setDecimalScale(decimalScale == null ? 4 : Math.max(0, Math.min(4, decimalScale)));
        u.setStatus("ENABLED");
        u.setVersion(0);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        try {
            unitMapper.insert(u);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "计量单位名称已存在");
        }
        auditLogService.append("MASTER", "CREATE", "UNIT", u.getId(), u.getUnitName(), null, u);
        return u;
    }

    public List<MstSkuCategory> listCategories() {
        TenantContext ctx = TenantContextHolder.require();
        return categoryMapper.selectList(new LambdaQueryWrapper<MstSkuCategory>()
                .eq(MstSkuCategory::getBookId, ctx.bookId())
                .orderByAsc(MstSkuCategory::getSortOrder, MstSkuCategory::getId));
    }

    @Transactional
    public MstSkuCategory createCategory(String categoryCode, String categoryName, Long parentId) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstSkuCategory c = new MstSkuCategory();
        c.setTenantId(ctx.tenantId());
        c.setBookId(ctx.bookId());
        c.setParentId(parentId == null ? 0L : parentId);
        c.setCategoryCode(categoryCode.trim().toUpperCase());
        c.setCategoryName(categoryName.trim());
        c.setSortOrder(10);
        c.setStatus("ENABLED");
        c.setVersion(0);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        try {
            categoryMapper.insert(c);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "分类编码已存在");
        }
        return c;
    }

    // ==================== 结算方式 & 结算账户 ====================

    public List<MstSettlementMethod> listSettlementMethods() {
        TenantContext ctx = TenantContextHolder.require();
        return settlementMethodMapper.selectList(new LambdaQueryWrapper<MstSettlementMethod>()
                .eq(MstSettlementMethod::getBookId, ctx.bookId())
                .orderByAsc(MstSettlementMethod::getId));
    }

    public List<MstAccount> listAccounts(boolean includeDisabled) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstAccount> qw = new LambdaQueryWrapper<MstAccount>()
                .eq(MstAccount::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstAccount::getStatus, "ENABLED");
        return accountMapper.selectList(qw.orderByAsc(MstAccount::getId));
    }

    @Transactional
    public MstAccount createAccount(String accountCode, String accountName, String accountType,
                                    String bankName, String bankAccountNo) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstAccount a = new MstAccount();
        a.setTenantId(ctx.tenantId());
        a.setBookId(ctx.bookId());
        a.setAccountCode(accountCode.trim().toUpperCase());
        a.setAccountName(accountName.trim());
        a.setAccountType(accountType == null ? "BANK" : accountType.trim().toUpperCase());
        a.setBankName(trimOrNull(bankName));
        a.setBankAccountNo(trimOrNull(bankAccountNo));
        a.setStatus("ENABLED");
        a.setVersion(0);
        a.setCreatedBy(ctx.memberId());
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        try {
            accountMapper.insert(a);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "结算账户编码已存在");
        }
        auditLogService.append("MASTER", "CREATE", "ACCOUNT", a.getId(), a.getAccountCode(), null, a);
        return a;
    }

    @Transactional
    public MstAccount updateAccount(Long id, String accountName, String bankName, String bankAccountNo, String status) {
        TenantContext ctx = TenantContextHolder.require();
        MstAccount a = accountMapper.selectOne(new LambdaQueryWrapper<MstAccount>()
                .eq(MstAccount::getBookId, ctx.bookId()).eq(MstAccount::getId, id));
        if (a == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "结算账户不存在");
        if (accountName != null && !accountName.isBlank()) a.setAccountName(accountName.trim());
        a.setBankName(trimOrNull(bankName));
        a.setBankAccountNo(trimOrNull(bankAccountNo));
        if (status != null && !status.isBlank()) a.setStatus(status);
        a.setUpdatedBy(ctx.memberId());
        a.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        accountMapper.updateById(a);
        auditLogService.append("MASTER", "UPDATE", "ACCOUNT", a.getId(), a.getAccountCode(), null, a);
        return a;
    }

    // ==================== 部门 & 员工 ====================

    public List<MstDepartment> listDepartments() {
        TenantContext ctx = TenantContextHolder.require();
        return departmentMapper.selectList(new LambdaQueryWrapper<MstDepartment>()
                .eq(MstDepartment::getBookId, ctx.bookId())
                .orderByAsc(MstDepartment::getId));
    }

    @Transactional
    public MstDepartment createDepartment(String deptCode, String deptName, Long parentId) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstDepartment d = new MstDepartment();
        d.setTenantId(ctx.tenantId());
        d.setBookId(ctx.bookId());
        d.setParentId(parentId == null ? 0L : parentId);
        d.setDeptCode(deptCode.trim().toUpperCase());
        d.setDeptName(deptName.trim());
        d.setStatus("ENABLED");
        d.setVersion(0);
        d.setCreatedBy(ctx.memberId());
        d.setCreatedAt(now);
        d.setUpdatedAt(now);
        try {
            departmentMapper.insert(d);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "部门编码已存在");
        }
        return d;
    }

    public List<MstEmployee> listEmployees() {
        TenantContext ctx = TenantContextHolder.require();
        return employeeMapper.selectList(new LambdaQueryWrapper<MstEmployee>()
                .eq(MstEmployee::getBookId, ctx.bookId())
                .orderByAsc(MstEmployee::getId));
    }

    @Transactional
    public MstEmployee createEmployee(String empCode, String empName, Long deptId, String mobile, Boolean isSalesman) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstEmployee e = new MstEmployee();
        e.setTenantId(ctx.tenantId());
        e.setBookId(ctx.bookId());
        e.setEmpCode(empCode.trim().toUpperCase());
        e.setEmpName(empName.trim());
        e.setDeptId(deptId);
        e.setMobile(trimOrNull(mobile));
        e.setIsSalesman(!Boolean.FALSE.equals(isSalesman));
        e.setStatus("ENABLED");
        e.setVersion(0);
        e.setCreatedBy(ctx.memberId());
        e.setCreatedAt(now);
        e.setUpdatedAt(now);
        try {
            employeeMapper.insert(e);
        } catch (DuplicateKeyException e1) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "员工编码已存在");
        }
        return e;
    }

    // ==================== 供跨模块解析档案编码（严格遵守模块化边界） ====================

    public Map<String, MstWarehouse> mapWarehousesByCode() {
        return listWarehouses(false).stream()
                .collect(Collectors.toMap(MstWarehouse::getWarehouseCode, Function.identity(), (a, b) -> a));
    }

    public Map<String, MstSku> mapSkusByCode() {
        TenantContext ctx = TenantContextHolder.require();
        return skuMapper.selectList(new LambdaQueryWrapper<MstSku>()
                        .eq(MstSku::getBookId, ctx.bookId())
                        .eq(MstSku::getStatus, "ENABLED"))
                .stream()
                .collect(Collectors.toMap(MstSku::getSkuCode, Function.identity(), (a, b) -> a));
    }

    public Map<String, MstPartner> mapPartnersByCode() {
        TenantContext ctx = TenantContextHolder.require();
        return partnerMapper.selectList(new LambdaQueryWrapper<MstPartner>()
                        .eq(MstPartner::getBookId, ctx.bookId())
                        .eq(MstPartner::getStatus, "ENABLED"))
                .stream()
                .collect(Collectors.toMap(MstPartner::getPartnerCode, Function.identity(), (a, b) -> a));
    }

    public Map<String, MstAccount> mapAccountsByCode() {
        return listAccounts(false).stream()
                .collect(Collectors.toMap(MstAccount::getAccountCode, Function.identity(), (a, b) -> a));
    }

    public Map<Long, MstWarehouse> mapWarehousesById() {
        return listWarehouses(true).stream()
                .collect(Collectors.toMap(MstWarehouse::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Long, MstSku> mapSkusById() {
        TenantContext ctx = TenantContextHolder.require();
        return skuMapper.selectList(new LambdaQueryWrapper<MstSku>()
                        .eq(MstSku::getBookId, ctx.bookId()))
                .stream()
                .collect(Collectors.toMap(MstSku::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Long, MstPartner> mapPartnersById() {
        TenantContext ctx = TenantContextHolder.require();
        return partnerMapper.selectList(new LambdaQueryWrapper<MstPartner>()
                        .eq(MstPartner::getBookId, ctx.bookId()))
                .stream()
                .collect(Collectors.toMap(MstPartner::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Long, MstAccount> mapAccountsById() {
        return listAccounts(true).stream()
                .collect(Collectors.toMap(MstAccount::getId, Function.identity(), (a, b) -> a));
    }

    private BigDecimal scalePrice(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP) : val.setScale(6, RoundingMode.HALF_UP);
    }

    private MstSku applySkuMask(MstSku sku, TenantContext ctx) {
        if (!ctx.canViewPurchasePrice()) {
            sku.setRefPurchasePrice(null);
        }
        return sku;
    }

    private MstPartner applyPartnerMask(MstPartner partner, TenantContext ctx) {
        if (!ctx.canViewContactMobile() && partner.getContactMobile() != null && partner.getContactMobile().length() >= 7) {
            String m = partner.getContactMobile();
            partner.setContactMobile(m.substring(0, 3) + "****" + m.substring(m.length() - 4));
        }
        return partner;
    }

    private String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
