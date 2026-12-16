package com.shengyitong.erp.master.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.config.TenantBootstrapHook;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.security.SensitiveMasks;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.master.entity.*;
import com.shengyitong.erp.master.mapper.*;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.system.service.CodeGeneratorService;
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
    private final DataScopeService dataScopeService;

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
                             AuditLogService auditLogService,
                             DataScopeService dataScopeService) {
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
        this.dataScopeService = dataScopeService;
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
            wh.setCategoryName("00 未分类");
            wh.setWarehouseType("NORMAL");
            wh.setIsDefault(true);
            wh.setAllowNegativeStock(false);
            wh.setIncludeInAvailable(true);
            wh.setStatus("ENABLED");
            wh.setVersion(0);
            wh.setCreatedAt(now);
            wh.setUpdatedAt(now);
            warehouseMapper.insert(wh);
        }

        // 2) 预置计量单位（14 项常用计量单位）
        if (unitMapper.selectCount(new LambdaQueryWrapper<MstUnit>().eq(MstUnit::getBookId, bookId)) == 0) {
            String[][] unitDefs = {
                    {"01", "米", "4", "m 米"},
                    {"02", "千克", "4", "kg 千克 公斤"},
                    {"03", "个", "0", "个"},
                    {"04", "件", "0", "件"},
                    {"05", "包", "0", "包"},
                    {"06", "双", "0", "双"},
                    {"07", "台", "0", "台"},
                    {"08", "套", "0", "套"},
                    {"09", "手", "0", "手"},
                    {"10", "条", "0", "条"},
                    {"11", "瓶", "0", "瓶"},
                    {"12", "盒", "0", "盒"},
                    {"13", "箱", "0", "箱"},
                    {"14", "袋", "0", "袋"}
            };
            for (String[] ud : unitDefs) {
                MstUnit u = new MstUnit();
                u.setTenantId(tenantId);
                u.setBookId(bookId);
                u.setUnitCode(ud[0]);
                u.setUnitName(ud[1]);
                u.setDecimalScale(Integer.parseInt(ud[2]));
                u.setUnitType("SINGLE");
                u.setIsDefault("04".equals(ud[0]));
                u.setMatchNames(ud[3]);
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

        // 4) 默认部门与管理员员工档案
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
            emp.setGender("UNKNOWN");
            emp.setDeptId(deptId);
            emp.setIsSalesman(true);
            emp.setUserType("系统管理员");
            emp.setIsAuthorized(true);
            emp.setStatus("ENABLED");
            emp.setVersion(0);
            emp.setCreatedBy(ownerMemberId);
            emp.setCreatedAt(now);
            emp.setUpdatedAt(now);
            employeeMapper.insert(emp);
        }

        // 5) 结算方式（7 项常用结算方式）
        if (settlementMethodMapper.selectCount(new LambdaQueryWrapper<MstSettlementMethod>().eq(MstSettlementMethod::getBookId, bookId)) == 0) {
            String[][] methods = {
                    {"01", "现金", "现金"},
                    {"02", "微信", "微信"},
                    {"03", "支付宝", "支付宝"},
                    {"04", "信用卡", "信用卡"},
                    {"05", "银行汇票", "银行汇票"},
                    {"06", "银行本票", "银行本票"},
                    {"07", "支票", "支票"}
            };
            int idx = 1;
            for (String[] m : methods) {
                MstSettlementMethod sm = new MstSettlementMethod();
                sm.setTenantId(tenantId);
                sm.setBookId(bookId);
                sm.setMethodCode(m[0]);
                sm.setMethodName(m[1]);
                sm.setFeeRate(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
                sm.setSupportReceipt(true);
                sm.setSupportPayment(true);
                sm.setIsPreset(true);
                sm.setSortOrder(idx++);
                sm.setRemark(m[2]);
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
            cash.setCurrency("CNY");
            cash.setIsDefault(true);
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
            bank.setCurrency("CNY");
            bank.setIsDefault(false);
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
                    .or().like(MstSku::getSpec, keyword)
                    .or().like(MstSku::getAliasName, keyword)
                    .or().like(MstSku::getMnemonicCode, keyword)
                    .or().like(MstSku::getBarcode, keyword)
                    .or().like(MstSku::getAuxBarcode, keyword));
        }
        if (categoryId != null) {
            qw.eq(MstSku::getCategoryId, categoryId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(MstSku::getStatus, normalizeStatus(status));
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
        MstSku in = new MstSku();
        in.setSkuCode(skuCode);
        in.setSkuName(skuName);
        in.setSpec(spec);
        in.setBarcode(barcode);
        in.setCategoryId(categoryId);
        in.setBaseUnitId(baseUnitId);
        in.setRefPurchasePrice(refPurchasePrice);
        in.setRefSalePrice(refSalePrice);
        in.setTaxRate(taxRate);
        return createSkuEntity(in);
    }

    @Transactional
    public MstSku createSkuEntity(MstSku in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Long catId = in.getCategoryId();
        if (catId == null) {
            MstSkuCategory first = categoryMapper.selectOne(new LambdaQueryWrapper<MstSkuCategory>()
                    .eq(MstSkuCategory::getBookId, ctx.bookId()).orderByAsc(MstSkuCategory::getId).last("LIMIT 1"));
            catId = first != null ? first.getId() : 0L;
        }

        MstSku sku = new MstSku();
        sku.setTenantId(ctx.tenantId());
        sku.setBookId(ctx.bookId());
        sku.setSkuCode(in.getSkuCode() != null && !in.getSkuCode().isBlank()
                ? in.getSkuCode().trim()
                : codeGeneratorService.nextCode("MASTER", "SKU", LocalDate.now(ZoneOffset.UTC)));
        sku.setSkuName(in.getSkuName().trim());
        sku.setSpec(in.getSpec() == null ? "" : in.getSpec().trim());
        sku.setAliasName(trimOrNull(in.getAliasName()));
        sku.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        sku.setBarcode(trimOrNull(in.getBarcode()));
        sku.setAuxBarcode(trimOrNull(in.getAuxBarcode()));
        sku.setBarcodeType(in.getBarcodeType() == null || in.getBarcodeType().isBlank() ? "EAN13" : in.getBarcodeType().trim().toUpperCase());
        sku.setCategoryId(catId);
        sku.setBrandId(in.getBrandId());
        sku.setSkuType(in.getSkuType() == null || in.getSkuType().isBlank() ? "GOODS" : in.getSkuType().trim().toUpperCase());
        sku.setCostingMethod(in.getCostingMethod() == null || in.getCostingMethod().isBlank() ? "MOVING_AVG" : in.getCostingMethod().trim().toUpperCase());
        sku.setOriginPlace(trimOrNull(in.getOriginPlace()));
        sku.setDefaultSupplierId(in.getDefaultSupplierId());
        sku.setBaseUnitId(in.getBaseUnitId());
        sku.setMultiUnitEnabled(Boolean.TRUE.equals(in.getMultiUnitEnabled()));
        sku.setAuxUnitId(in.getAuxUnitId());
        sku.setAuxConvertRate(in.getAuxConvertRate());
        sku.setAuxUnitName(trimOrNull(in.getAuxUnitName()));
        sku.setPurchaseUnitName(trimOrNull(in.getPurchaseUnitName()));
        sku.setSaleUnitName(trimOrNull(in.getSaleUnitName()));
        sku.setStockUnitName(trimOrNull(in.getStockUnitName()));
        sku.setWeight(in.getWeight());
        sku.setVolume(in.getVolume());
        sku.setRefPurchasePrice(scalePrice(in.getRefPurchasePrice()));
        sku.setLastPurchasePrice(scalePrice(in.getLastPurchasePrice()));
        sku.setRefSalePrice(scalePrice(in.getRefSalePrice()));
        sku.setWholesalePrice(scalePrice(in.getWholesalePrice()));
        sku.setTier1Price(scalePrice(in.getTier1Price()));
        sku.setTier2Price(scalePrice(in.getTier2Price()));
        sku.setMemberPrice(scalePrice(in.getMemberPrice()));
        sku.setRefCost(scalePrice(in.getRefCost()));
        sku.setMinSalePrice(scalePrice(in.getMinSalePrice()));
        sku.setTaxRate(in.getTaxRate() == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP) : in.getTaxRate().setScale(6, RoundingMode.HALF_UP));
        sku.setTaxCategoryCode(trimOrNull(in.getTaxCategoryCode()));
        sku.setDefaultWhId(in.getDefaultWhId());
        sku.setBinLocation(trimOrNull(in.getBinLocation()));
        sku.setMinStockQty(in.getMinStockQty());
        sku.setMaxStockQty(in.getMaxStockQty());
        sku.setBatchManaged(Boolean.TRUE.equals(in.getBatchManaged()));
        sku.setShelfLifeManaged(Boolean.TRUE.equals(in.getShelfLifeManaged()));
        sku.setShelfLifeDays(in.getShelfLifeDays());
        sku.setWarningDays(in.getWarningDays());
        sku.setSerialManaged(Boolean.TRUE.equals(in.getSerialManaged()));
        sku.setRemark(trimOrNull(in.getRemark()));
        sku.setExtJson(trimOrNull(in.getExtJson()));
        sku.setStatus(in.getStatus() == null ? "ENABLED" : normalizeStatus(in.getStatus()));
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
        MstSku in = new MstSku();
        in.setSkuName(skuName);
        in.setSpec(spec);
        in.setBarcode(barcode);
        in.setCategoryId(categoryId);
        in.setBaseUnitId(baseUnitId);
        in.setRefPurchasePrice(refPurchasePrice);
        in.setRefSalePrice(refSalePrice);
        in.setTaxRate(taxRate);
        in.setVersion(version);
        return updateSkuEntity(id, in);
    }

    @Transactional
    public MstSku updateSkuEntity(Long id, MstSku in) {
        TenantContext ctx = TenantContextHolder.require();
        MstSku existing = skuMapper.selectOne(new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId())
                .eq(MstSku::getId, id));
        if (existing == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "商品不存在");
        }
        if (in.getVersion() != null && !in.getVersion().equals(existing.getVersion())) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }

        if (in.getSkuName() != null && !in.getSkuName().isBlank()) existing.setSkuName(in.getSkuName().trim());
        if (in.getSpec() != null) existing.setSpec(in.getSpec().trim());
        if (in.getAliasName() != null) existing.setAliasName(trimOrNull(in.getAliasName()));
        if (in.getMnemonicCode() != null) existing.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        existing.setBarcode(trimOrNull(in.getBarcode()));
        if (in.getAuxBarcode() != null) existing.setAuxBarcode(trimOrNull(in.getAuxBarcode()));
        if (in.getBarcodeType() != null && !in.getBarcodeType().isBlank()) existing.setBarcodeType(in.getBarcodeType().trim().toUpperCase());
        if (in.getCategoryId() != null) existing.setCategoryId(in.getCategoryId());
        existing.setBrandId(in.getBrandId());
        if (in.getSkuType() != null && !in.getSkuType().isBlank()) existing.setSkuType(in.getSkuType().trim().toUpperCase());
        if (in.getCostingMethod() != null && !in.getCostingMethod().isBlank()) existing.setCostingMethod(in.getCostingMethod().trim().toUpperCase());
        if (in.getOriginPlace() != null) existing.setOriginPlace(trimOrNull(in.getOriginPlace()));
        existing.setDefaultSupplierId(in.getDefaultSupplierId());
        if (in.getBaseUnitId() != null) existing.setBaseUnitId(in.getBaseUnitId());
        if (in.getMultiUnitEnabled() != null) existing.setMultiUnitEnabled(in.getMultiUnitEnabled());
        existing.setAuxUnitId(in.getAuxUnitId());
        existing.setAuxConvertRate(in.getAuxConvertRate());
        if (in.getAuxUnitName() != null) existing.setAuxUnitName(trimOrNull(in.getAuxUnitName()));
        if (in.getPurchaseUnitName() != null) existing.setPurchaseUnitName(trimOrNull(in.getPurchaseUnitName()));
        if (in.getSaleUnitName() != null) existing.setSaleUnitName(trimOrNull(in.getSaleUnitName()));
        if (in.getStockUnitName() != null) existing.setStockUnitName(trimOrNull(in.getStockUnitName()));
        existing.setWeight(in.getWeight());
        existing.setVolume(in.getVolume());
        if (in.getRefPurchasePrice() != null && ctx.canViewPurchasePrice()) {
            existing.setRefPurchasePrice(scalePrice(in.getRefPurchasePrice()));
        }
        if (in.getLastPurchasePrice() != null && ctx.canViewPurchasePrice()) {
            existing.setLastPurchasePrice(scalePrice(in.getLastPurchasePrice()));
        }
        if (in.getRefSalePrice() != null) existing.setRefSalePrice(scalePrice(in.getRefSalePrice()));
        if (in.getWholesalePrice() != null) existing.setWholesalePrice(scalePrice(in.getWholesalePrice()));
        if (in.getTier1Price() != null) existing.setTier1Price(scalePrice(in.getTier1Price()));
        if (in.getTier2Price() != null) existing.setTier2Price(scalePrice(in.getTier2Price()));
        if (in.getMemberPrice() != null) existing.setMemberPrice(scalePrice(in.getMemberPrice()));
        if (in.getRefCost() != null) existing.setRefCost(scalePrice(in.getRefCost()));
        if (in.getMinSalePrice() != null) existing.setMinSalePrice(scalePrice(in.getMinSalePrice()));
        if (in.getTaxRate() != null) existing.setTaxRate(in.getTaxRate().setScale(6, RoundingMode.HALF_UP));
        if (in.getTaxCategoryCode() != null) existing.setTaxCategoryCode(trimOrNull(in.getTaxCategoryCode()));
        existing.setDefaultWhId(in.getDefaultWhId());
        if (in.getBinLocation() != null) existing.setBinLocation(trimOrNull(in.getBinLocation()));
        existing.setMinStockQty(in.getMinStockQty());
        existing.setMaxStockQty(in.getMaxStockQty());
        if (in.getBatchManaged() != null) existing.setBatchManaged(in.getBatchManaged());
        if (in.getShelfLifeManaged() != null) existing.setShelfLifeManaged(in.getShelfLifeManaged());
        existing.setShelfLifeDays(in.getShelfLifeDays());
        existing.setWarningDays(in.getWarningDays());
        if (in.getSerialManaged() != null) existing.setSerialManaged(in.getSerialManaged());
        if (in.getRemark() != null) existing.setRemark(trimOrNull(in.getRemark()));
        if (in.getExtJson() != null) existing.setExtJson(trimOrNull(in.getExtJson()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) existing.setStatus(normalizeStatus(in.getStatus()));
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
    public MstSku updateSkuBarcode(Long id, String barcode, String auxBarcode, String barcodeType) {
        TenantContext ctx = TenantContextHolder.require();
        MstSku existing = skuMapper.selectOne(new LambdaQueryWrapper<MstSku>()
                .eq(MstSku::getBookId, ctx.bookId())
                .eq(MstSku::getId, id));
        if (existing == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "商品不存在");
        existing.setBarcode(trimOrNull(barcode));
        if (auxBarcode != null) existing.setAuxBarcode(trimOrNull(auxBarcode));
        if (barcodeType != null && !barcodeType.isBlank()) existing.setBarcodeType(barcodeType.trim().toUpperCase());
        existing.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            skuMapper.updateById(existing);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "条形码已被其他商品占用");
        }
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
                    .or().like(MstPartner::getShortName, keyword)
                    .or().like(MstPartner::getMnemonicCode, keyword)
                    .or().like(MstPartner::getContactName, keyword)
                    .or().like(MstPartner::getContactMobile, keyword));
        }
        if (status != null && !status.isBlank()) {
            qw.eq(MstPartner::getStatus, normalizeStatus(status));
        }
        qw.orderByDesc(MstPartner::getId);
        if (dataScopeService.partnerDataUnrestricted()) {
            Page<MstPartner> p = partnerMapper.selectPage(new Page<>(page, size), qw);
            List<MstPartner> masked = p.getRecords().stream().map(item -> applyPartnerMask(item, ctx)).toList();
            return new PageResult<>(masked, p.getTotal(), page, size);
        }
        List<MstPartner> filtered = partnerMapper.selectList(qw).stream()
                .filter(item -> dataScopeService.partnerVisible(item.getId(), item.getDeptId(), item.getSalesmanId()))
                .toList();
        int from = (int) Math.min(Math.max(0, (page - 1) * size), filtered.size());
        int to = (int) Math.min(from + size, filtered.size());
        List<MstPartner> masked = filtered.subList(from, to).stream().map(item -> applyPartnerMask(item, ctx)).toList();
        return new PageResult<>(masked, filtered.size(), page, size);
    }

    @Transactional
    public MstPartner createPartner(String partnerCode, String partnerName, String partnerRole,
                                    String contactName, String contactMobile, String address,
                                    Long deptId, Long salesmanId, String customerLevelEnum,
                                    String paymentTermEnum, BigDecimal creditLimit, String taxNo, String remark) {
        MstPartner in = new MstPartner();
        in.setPartnerCode(partnerCode);
        in.setPartnerName(partnerName);
        in.setPartnerRole(partnerRole);
        in.setContactName(contactName);
        in.setContactMobile(contactMobile);
        in.setAddress(address);
        in.setDeptId(deptId);
        in.setSalesmanId(salesmanId);
        in.setCustomerLevelEnum(customerLevelEnum);
        in.setPaymentTermEnum(paymentTermEnum);
        in.setCreditLimit(creditLimit);
        in.setTaxNo(taxNo);
        in.setRemark(remark);
        return createPartnerEntity(in);
    }

    @Transactional
    public MstPartner createPartnerEntity(MstPartner in) {
        TenantContext ctx = TenantContextHolder.require();
        String role = in.getPartnerRole() == null ? "CUSTOMER" : in.getPartnerRole().trim().toUpperCase();
        if (!List.of("CUSTOMER", "SUPPLIER", "BOTH").contains(role)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "往来单位角色仅支持 CUSTOMER / SUPPLIER / BOTH");
        }
        dataScopeService.assertCanPlacePartner(null, in.getDeptId(), in.getSalesmanId(), in.getDefaultWarehouseId());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String targetCode = "SUPPLIER".equals(role) ? "SUPPLIER" : "CUSTOMER";

        MstPartner p = new MstPartner();
        p.setTenantId(ctx.tenantId());
        p.setBookId(ctx.bookId());
        p.setPartnerCode(in.getPartnerCode() != null && !in.getPartnerCode().isBlank()
                ? in.getPartnerCode().trim()
                : codeGeneratorService.nextCode("MASTER", targetCode, LocalDate.now(ZoneOffset.UTC)));
        p.setPartnerName(in.getPartnerName().trim());
        p.setShortName(trimOrNull(in.getShortName()));
        p.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        p.setPartnerRole(role);
        p.setCategoryId(in.getCategoryId());
        p.setCategoryName(in.getCategoryName() == null || in.getCategoryName().isBlank() ? "00 未分类" : in.getCategoryName().trim());
        p.setRegionCode(trimOrNull(in.getRegionCode()));
        p.setContactName(trimOrNull(in.getContactName()));
        p.setContactMobile(trimOrNull(in.getContactMobile()));
        p.setContactPhone(trimOrNull(in.getContactPhone()));
        p.setEmail(trimOrNull(in.getEmail()));
        p.setWechatNo(trimOrNull(in.getWechatNo()));
        p.setReceiverName(trimOrNull(in.getReceiverName()));
        p.setReceiverMobile(trimOrNull(in.getReceiverMobile()));
        p.setAddress(trimOrNull(in.getAddress()));
        p.setLongitude(trimOrNull(in.getLongitude()));
        p.setLatitude(trimOrNull(in.getLatitude()));
        p.setDeliveryMethod(trimOrNull(in.getDeliveryMethod()));
        p.setDeptId(in.getDeptId());
        p.setSalesmanId(in.getSalesmanId());
        p.setCustomerLevelEnum(trimOrNull(in.getCustomerLevelEnum()));
        p.setPriceLevelEnum(trimOrNull(in.getPriceLevelEnum()));
        p.setDiscountRate(in.getDiscountRate() == null ? new BigDecimal("100.00") : in.getDiscountRate().setScale(2, RoundingMode.HALF_UP));
        p.setTaxRate(in.getTaxRate() == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        p.setPaymentTermEnum(trimOrNull(in.getPaymentTermEnum()));
        p.setCreditDays(in.getCreditDays() == null ? 0 : Math.max(0, in.getCreditDays()));
        p.setCreditLimit(in.getCreditLimit() == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : in.getCreditLimit().setScale(2, RoundingMode.HALF_UP));
        p.setDefaultWarehouseId(in.getDefaultWarehouseId());
        p.setDefaultSettlementMethodId(in.getDefaultSettlementMethodId());
        p.setDefaultAccountId(in.getDefaultAccountId());
        p.setTaxNo(trimOrNull(in.getTaxNo()));
        p.setInvoiceTitle(trimOrNull(in.getInvoiceTitle()));
        p.setInvoiceType(in.getInvoiceType() == null || in.getInvoiceType().isBlank() ? "NONE" : in.getInvoiceType().trim().toUpperCase());
        p.setBankName(trimOrNull(in.getBankName()));
        p.setBankAccountNo(trimOrNull(in.getBankAccountNo()));
        p.setInvoicePhone(trimOrNull(in.getInvoicePhone()));
        p.setInvoiceAddress(trimOrNull(in.getInvoiceAddress()));
        p.setRemark(trimOrNull(in.getRemark()));
        p.setExtJson(trimOrNull(in.getExtJson()));
        p.setStatus(in.getStatus() == null ? "ENABLED" : normalizeStatus(in.getStatus()));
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
        MstPartner in = new MstPartner();
        in.setPartnerName(partnerName);
        in.setPartnerRole(partnerRole);
        in.setContactName(contactName);
        in.setContactMobile(contactMobile);
        in.setAddress(address);
        in.setDeptId(deptId);
        in.setSalesmanId(salesmanId);
        in.setCustomerLevelEnum(customerLevelEnum);
        in.setPaymentTermEnum(paymentTermEnum);
        in.setCreditLimit(creditLimit);
        in.setTaxNo(taxNo);
        in.setRemark(remark);
        in.setVersion(version);
        return updatePartnerEntity(id, in);
    }

    @Transactional
    public MstPartner updatePartnerEntity(Long id, MstPartner in) {
        TenantContext ctx = TenantContextHolder.require();
        MstPartner p = partnerMapper.selectOne(new LambdaQueryWrapper<MstPartner>()
                .eq(MstPartner::getBookId, ctx.bookId())
                .eq(MstPartner::getId, id));
        if (p == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "往来单位不存在");
        }
        if (!dataScopeService.partnerVisible(p.getId(), p.getDeptId(), p.getSalesmanId())) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "无权访问该往来单位");
        }
        if (in.getVersion() != null && !in.getVersion().equals(p.getVersion())) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }
        if (in.getPartnerName() != null && !in.getPartnerName().isBlank()) p.setPartnerName(in.getPartnerName().trim());
        if (in.getShortName() != null) p.setShortName(trimOrNull(in.getShortName()));
        if (in.getMnemonicCode() != null) p.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        if (in.getPartnerRole() != null && !in.getPartnerRole().isBlank()) p.setPartnerRole(in.getPartnerRole().trim().toUpperCase());
        if (in.getCategoryName() != null && !in.getCategoryName().isBlank()) p.setCategoryName(in.getCategoryName().trim());
        if (in.getRegionCode() != null) p.setRegionCode(trimOrNull(in.getRegionCode()));
        if (in.getContactName() != null) p.setContactName(trimOrNull(in.getContactName()));
        if (ctx.canViewContactMobile() && in.getContactMobile() != null) {
            p.setContactMobile(trimOrNull(in.getContactMobile()));
        }
        if (in.getContactPhone() != null) p.setContactPhone(trimOrNull(in.getContactPhone()));
        if (in.getEmail() != null) p.setEmail(trimOrNull(in.getEmail()));
        if (in.getWechatNo() != null) p.setWechatNo(trimOrNull(in.getWechatNo()));
        if (in.getReceiverName() != null) p.setReceiverName(trimOrNull(in.getReceiverName()));
        if (in.getReceiverMobile() != null) p.setReceiverMobile(trimOrNull(in.getReceiverMobile()));
        if (in.getAddress() != null) p.setAddress(trimOrNull(in.getAddress()));
        if (in.getLongitude() != null) p.setLongitude(trimOrNull(in.getLongitude()));
        if (in.getLatitude() != null) p.setLatitude(trimOrNull(in.getLatitude()));
        if (in.getDeliveryMethod() != null) p.setDeliveryMethod(trimOrNull(in.getDeliveryMethod()));
        p.setDeptId(in.getDeptId());
        p.setSalesmanId(in.getSalesmanId());
        if (in.getCustomerLevelEnum() != null) p.setCustomerLevelEnum(trimOrNull(in.getCustomerLevelEnum()));
        if (in.getPriceLevelEnum() != null) p.setPriceLevelEnum(trimOrNull(in.getPriceLevelEnum()));
        if (in.getDiscountRate() != null) p.setDiscountRate(in.getDiscountRate().setScale(2, RoundingMode.HALF_UP));
        if (in.getTaxRate() != null) p.setTaxRate(in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        if (in.getPaymentTermEnum() != null) p.setPaymentTermEnum(trimOrNull(in.getPaymentTermEnum()));
        if (in.getCreditDays() != null) p.setCreditDays(Math.max(0, in.getCreditDays()));
        if (in.getCreditLimit() != null) p.setCreditLimit(in.getCreditLimit().setScale(2, RoundingMode.HALF_UP));
        p.setDefaultWarehouseId(in.getDefaultWarehouseId());
        p.setDefaultSettlementMethodId(in.getDefaultSettlementMethodId());
        p.setDefaultAccountId(in.getDefaultAccountId());
        if (in.getTaxNo() != null) p.setTaxNo(trimOrNull(in.getTaxNo()));
        if (in.getInvoiceTitle() != null) p.setInvoiceTitle(trimOrNull(in.getInvoiceTitle()));
        if (in.getInvoiceType() != null && !in.getInvoiceType().isBlank()) p.setInvoiceType(in.getInvoiceType().trim().toUpperCase());
        if (in.getBankName() != null) p.setBankName(trimOrNull(in.getBankName()));
        if (in.getBankAccountNo() != null) p.setBankAccountNo(trimOrNull(in.getBankAccountNo()));
        if (in.getInvoicePhone() != null) p.setInvoicePhone(trimOrNull(in.getInvoicePhone()));
        if (in.getInvoiceAddress() != null) p.setInvoiceAddress(trimOrNull(in.getInvoiceAddress()));
        if (in.getRemark() != null) p.setRemark(trimOrNull(in.getRemark()));
        if (in.getExtJson() != null) p.setExtJson(trimOrNull(in.getExtJson()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) p.setStatus(normalizeStatus(in.getStatus()));
        dataScopeService.assertCanPlacePartner(p.getId(), p.getDeptId(), p.getSalesmanId(), p.getDefaultWarehouseId());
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
        if (!dataScopeService.partnerVisible(p.getId(), p.getDeptId(), p.getSalesmanId())) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "无权访问该往来单位");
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
        return warehouseMapper.selectList(qw.orderByAsc(MstWarehouse::getId)).stream()
                .filter(row -> dataScopeService.warehouseAllowed(row.getId()))
                .toList();
    }

    @Transactional
    public MstWarehouse createWarehouse(String warehouseCode, String warehouseName, String address, Boolean isDefault) {
        MstWarehouse in = new MstWarehouse();
        in.setWarehouseCode(warehouseCode);
        in.setWarehouseName(warehouseName);
        in.setAddress(address);
        in.setIsDefault(isDefault);
        return createWarehouseEntity(in);
    }

    @Transactional
    public MstWarehouse createWarehouseEntity(MstWarehouse in) {
        TenantContext ctx = TenantContextHolder.require();
        dataScopeService.assertCanCreateWarehouse();
        if (in.getManagerId() != null) {
            dataScopeService.assertEmployeeAccessible(in.getManagerId());
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstWarehouse wh = new MstWarehouse();
        wh.setTenantId(ctx.tenantId());
        wh.setBookId(ctx.bookId());
        wh.setWarehouseCode(in.getWarehouseCode() != null && !in.getWarehouseCode().isBlank()
                ? in.getWarehouseCode().trim().toUpperCase()
                : codeGeneratorService.nextCode("MASTER", "WAREHOUSE", LocalDate.now(ZoneOffset.UTC)));
        wh.setWarehouseName(in.getWarehouseName().trim());
        wh.setCategoryName(in.getCategoryName() == null || in.getCategoryName().isBlank() ? "00 未分类" : in.getCategoryName().trim());
        wh.setWarehouseType(in.getWarehouseType() == null || in.getWarehouseType().isBlank() ? "NORMAL" : in.getWarehouseType().trim().toUpperCase());
        wh.setManagerId(in.getManagerId());
        wh.setContactPhone(trimOrNull(in.getContactPhone()));
        wh.setRegionCode(trimOrNull(in.getRegionCode()));
        wh.setAddress(trimOrNull(in.getAddress()));
        wh.setRemark(trimOrNull(in.getRemark()));
        wh.setPlateNo(trimOrNull(in.getPlateNo()));
        wh.setLoadWeight(in.getLoadWeight());
        wh.setVehicleRemark(trimOrNull(in.getVehicleRemark()));
        wh.setExtJson(trimOrNull(in.getExtJson()));
        wh.setIsDefault(Boolean.TRUE.equals(in.getIsDefault()));
        wh.setAllowNegativeStock(Boolean.TRUE.equals(in.getAllowNegativeStock()));
        wh.setIncludeInAvailable(!Boolean.FALSE.equals(in.getIncludeInAvailable()));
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
        MstWarehouse in = new MstWarehouse();
        in.setWarehouseName(warehouseName);
        in.setAddress(address);
        in.setStatus(status);
        return updateWarehouseEntity(id, in);
    }

    @Transactional
    public MstWarehouse updateWarehouseEntity(Long id, MstWarehouse in) {
        TenantContext ctx = TenantContextHolder.require();
        MstWarehouse wh = warehouseMapper.selectOne(new LambdaQueryWrapper<MstWarehouse>()
                .eq(MstWarehouse::getBookId, ctx.bookId()).eq(MstWarehouse::getId, id));
        if (wh == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "仓库不存在");
        dataScopeService.assertWarehouse(wh.getId());
        if (in.getManagerId() != null) {
            dataScopeService.assertEmployeeAccessible(in.getManagerId());
        }
        if (in.getWarehouseName() != null && !in.getWarehouseName().isBlank()) wh.setWarehouseName(in.getWarehouseName().trim());
        if (in.getCategoryName() != null && !in.getCategoryName().isBlank()) wh.setCategoryName(in.getCategoryName().trim());
        if (in.getWarehouseType() != null && !in.getWarehouseType().isBlank()) wh.setWarehouseType(in.getWarehouseType().trim().toUpperCase());
        wh.setManagerId(in.getManagerId());
        if (in.getContactPhone() != null) wh.setContactPhone(trimOrNull(in.getContactPhone()));
        if (in.getRegionCode() != null) wh.setRegionCode(trimOrNull(in.getRegionCode()));
        if (in.getAddress() != null) wh.setAddress(trimOrNull(in.getAddress()));
        if (in.getRemark() != null) wh.setRemark(trimOrNull(in.getRemark()));
        if (in.getPlateNo() != null) wh.setPlateNo(trimOrNull(in.getPlateNo()));
        wh.setLoadWeight(in.getLoadWeight());
        if (in.getVehicleRemark() != null) wh.setVehicleRemark(trimOrNull(in.getVehicleRemark()));
        if (in.getExtJson() != null) wh.setExtJson(trimOrNull(in.getExtJson()));
        if (in.getIsDefault() != null) wh.setIsDefault(in.getIsDefault());
        if (in.getAllowNegativeStock() != null) wh.setAllowNegativeStock(in.getAllowNegativeStock());
        if (in.getIncludeInAvailable() != null) wh.setIncludeInAvailable(in.getIncludeInAvailable());
        if (in.getStatus() != null && !in.getStatus().isBlank()) wh.setStatus(normalizeStatus(in.getStatus()));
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
        MstUnit in = new MstUnit();
        in.setUnitName(unitName);
        in.setDecimalScale(decimalScale);
        return createUnitEntity(in);
    }

    @Transactional
    public MstUnit createUnitEntity(MstUnit in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstUnit u = new MstUnit();
        u.setTenantId(ctx.tenantId());
        u.setBookId(ctx.bookId());
        u.setUnitCode(in.getUnitCode() != null && !in.getUnitCode().isBlank()
                ? in.getUnitCode().trim()
                : nextSimpleCode("U", unitMapper.selectCount(new LambdaQueryWrapper<MstUnit>().eq(MstUnit::getBookId, ctx.bookId()))));
        u.setUnitName(in.getUnitName().trim());
        u.setDecimalScale(in.getDecimalScale() == null ? 4 : Math.max(0, Math.min(4, in.getDecimalScale())));
        u.setUnitType(in.getUnitType() == null || in.getUnitType().isBlank() ? "SINGLE" : in.getUnitType().trim().toUpperCase());
        u.setIsDefault(Boolean.TRUE.equals(in.getIsDefault()));
        u.setMatchNames(trimOrNull(in.getMatchNames()));
        u.setRemark(trimOrNull(in.getRemark()));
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

    @Transactional
    public MstUnit updateUnit(Long id, String unitName, Integer decimalScale, String status) {
        MstUnit in = new MstUnit();
        in.setUnitName(unitName);
        in.setDecimalScale(decimalScale);
        in.setStatus(status);
        return updateUnitEntity(id, in);
    }

    @Transactional
    public MstUnit updateUnitEntity(Long id, MstUnit in) {
        TenantContext ctx = TenantContextHolder.require();
        MstUnit u = unitMapper.selectOne(new LambdaQueryWrapper<MstUnit>()
                .eq(MstUnit::getBookId, ctx.bookId()).eq(MstUnit::getId, id));
        if (u == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "计量单位不存在");
        if (in.getUnitCode() != null) u.setUnitCode(trimOrNull(in.getUnitCode()));
        if (in.getUnitName() != null && !in.getUnitName().isBlank()) u.setUnitName(in.getUnitName().trim());
        if (in.getDecimalScale() != null) u.setDecimalScale(Math.max(0, Math.min(4, in.getDecimalScale())));
        if (in.getUnitType() != null && !in.getUnitType().isBlank()) u.setUnitType(in.getUnitType().trim().toUpperCase());
        if (in.getIsDefault() != null) u.setIsDefault(in.getIsDefault());
        if (in.getMatchNames() != null) u.setMatchNames(trimOrNull(in.getMatchNames()));
        if (in.getRemark() != null) u.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) u.setStatus(normalizeStatus(in.getStatus()));
        u.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            unitMapper.updateById(u);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "计量单位名称已存在");
        }
        auditLogService.append("MASTER", "UPDATE", "UNIT", u.getId(), u.getUnitName(), null, u);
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
        c.setCategoryCode(categoryCode != null && !categoryCode.isBlank()
                ? categoryCode.trim().toUpperCase()
                : codeGeneratorService.nextCode("MASTER", "SKU_CATEGORY", LocalDate.now(ZoneOffset.UTC)));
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
                .orderByAsc(MstSettlementMethod::getSortOrder, MstSettlementMethod::getId));
    }

    @Transactional
    public MstSettlementMethod createSettlementMethod(String methodCode, String methodName) {
        MstSettlementMethod in = new MstSettlementMethod();
        in.setMethodCode(methodCode);
        in.setMethodName(methodName);
        return createSettlementMethodEntity(in);
    }

    @Transactional
    public MstSettlementMethod createSettlementMethodEntity(MstSettlementMethod in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstSettlementMethod sm = new MstSettlementMethod();
        sm.setTenantId(ctx.tenantId());
        sm.setBookId(ctx.bookId());
        sm.setMethodCode(in.getMethodCode() != null && !in.getMethodCode().isBlank()
                ? in.getMethodCode().trim().toUpperCase()
                : nextSimpleCode("JS", settlementMethodMapper.selectCount(new LambdaQueryWrapper<MstSettlementMethod>().eq(MstSettlementMethod::getBookId, ctx.bookId()))));
        sm.setMethodName(in.getMethodName().trim());
        sm.setDefaultAccountId(in.getDefaultAccountId());
        sm.setFeeRate(in.getFeeRate() == null ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP) : in.getFeeRate().setScale(3, RoundingMode.HALF_UP));
        sm.setSupportReceipt(!Boolean.FALSE.equals(in.getSupportReceipt()));
        sm.setSupportPayment(!Boolean.FALSE.equals(in.getSupportPayment()));
        sm.setIsPreset(false);
        sm.setSortOrder(in.getSortOrder() == null ? 10 : in.getSortOrder());
        sm.setRemark(trimOrNull(in.getRemark()));
        sm.setStatus("ENABLED");
        sm.setVersion(0);
        sm.setCreatedAt(now);
        sm.setUpdatedAt(now);
        try {
            settlementMethodMapper.insert(sm);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "结算方式编码已存在");
        }
        auditLogService.append("MASTER", "CREATE", "SETTLEMENT_METHOD", sm.getId(), sm.getMethodCode(), null, sm);
        return sm;
    }

    @Transactional
    public MstSettlementMethod updateSettlementMethod(Long id, String methodName, String status) {
        MstSettlementMethod in = new MstSettlementMethod();
        in.setMethodName(methodName);
        in.setStatus(status);
        return updateSettlementMethodEntity(id, in);
    }

    @Transactional
    public MstSettlementMethod updateSettlementMethodEntity(Long id, MstSettlementMethod in) {
        TenantContext ctx = TenantContextHolder.require();
        MstSettlementMethod sm = settlementMethodMapper.selectOne(new LambdaQueryWrapper<MstSettlementMethod>()
                .eq(MstSettlementMethod::getBookId, ctx.bookId()).eq(MstSettlementMethod::getId, id));
        if (sm == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "结算方式不存在");
        if (in.getMethodName() != null && !in.getMethodName().isBlank()) sm.setMethodName(in.getMethodName().trim());
        sm.setDefaultAccountId(in.getDefaultAccountId());
        if (in.getFeeRate() != null) sm.setFeeRate(in.getFeeRate().setScale(3, RoundingMode.HALF_UP));
        if (in.getSupportReceipt() != null) sm.setSupportReceipt(in.getSupportReceipt());
        if (in.getSupportPayment() != null) sm.setSupportPayment(in.getSupportPayment());
        if (in.getSortOrder() != null) sm.setSortOrder(in.getSortOrder());
        if (in.getRemark() != null) sm.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) sm.setStatus(normalizeStatus(in.getStatus()));
        sm.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        settlementMethodMapper.updateById(sm);
        auditLogService.append("MASTER", "UPDATE", "SETTLEMENT_METHOD", sm.getId(), sm.getMethodCode(), null, sm);
        return sm;
    }

    public List<MstAccount> listAccounts(boolean includeDisabled) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstAccount> qw = new LambdaQueryWrapper<MstAccount>()
                .eq(MstAccount::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstAccount::getStatus, "ENABLED");
        return accountMapper.selectList(qw.orderByAsc(MstAccount::getId));
    }

    public void maskAccountsForRead(List<MstAccount> rows) {
        if (rows == null || TenantContextHolder.require().canViewContactMobile()) {
            return;
        }
        for (MstAccount row : rows) {
            row.setBankAccountNo(SensitiveMasks.bankAccount(row.getBankAccountNo()));
        }
    }

    public MstAccount maskAccountForRead(MstAccount row) {
        if (row != null) {
            maskAccountsForRead(List.of(row));
        }
        return row;
    }

    @Transactional
    public MstAccount createAccount(String accountCode, String accountName, String accountType,
                                    String bankName, String bankAccountNo) {
        MstAccount in = new MstAccount();
        in.setAccountCode(accountCode);
        in.setAccountName(accountName);
        in.setAccountType(accountType);
        in.setBankName(bankName);
        in.setBankAccountNo(bankAccountNo);
        return createAccountEntity(in);
    }

    @Transactional
    public MstAccount createAccountEntity(MstAccount in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstAccount a = new MstAccount();
        a.setTenantId(ctx.tenantId());
        a.setBookId(ctx.bookId());
        a.setAccountCode(in.getAccountCode() != null && !in.getAccountCode().isBlank()
                ? in.getAccountCode().trim().toUpperCase()
                : codeGeneratorService.nextCode("MASTER", "ACCOUNT", LocalDate.now(ZoneOffset.UTC)));
        a.setAccountName(in.getAccountName().trim());
        a.setAccountType(in.getAccountType() == null || in.getAccountType().isBlank() ? "BANK" : in.getAccountType().trim().toUpperCase());
        a.setBankName(trimOrNull(in.getBankName()));
        a.setBankBranch(trimOrNull(in.getBankBranch()));
        a.setAccountHolder(trimOrNull(in.getAccountHolder()));
        a.setBankAccountNo(trimOrNull(in.getBankAccountNo()));
        a.setDeptId(in.getDeptId());
        a.setDefaultMethodId(in.getDefaultMethodId());
        a.setBankLineNo(trimOrNull(in.getBankLineNo()));
        a.setCurrency(in.getCurrency() == null || in.getCurrency().isBlank() ? "CNY" : in.getCurrency().trim().toUpperCase());
        a.setIsDefault(Boolean.TRUE.equals(in.getIsDefault()));
        a.setRemark(trimOrNull(in.getRemark()));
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
        MstAccount in = new MstAccount();
        in.setAccountName(accountName);
        in.setBankName(bankName);
        in.setBankAccountNo(bankAccountNo);
        in.setStatus(status);
        return updateAccountEntity(id, in);
    }

    @Transactional
    public MstAccount updateAccountEntity(Long id, MstAccount in) {
        TenantContext ctx = TenantContextHolder.require();
        MstAccount a = accountMapper.selectOne(new LambdaQueryWrapper<MstAccount>()
                .eq(MstAccount::getBookId, ctx.bookId()).eq(MstAccount::getId, id));
        if (a == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "结算账户不存在");
        if (in.getAccountType() != null && !in.getAccountType().isBlank()) a.setAccountType(in.getAccountType().trim().toUpperCase());
        if (in.getAccountName() != null && !in.getAccountName().isBlank()) a.setAccountName(in.getAccountName().trim());
        if (in.getBankName() != null) a.setBankName(trimOrNull(in.getBankName()));
        if (in.getBankBranch() != null) a.setBankBranch(trimOrNull(in.getBankBranch()));
        if (in.getAccountHolder() != null) a.setAccountHolder(trimOrNull(in.getAccountHolder()));
        if (in.getBankAccountNo() != null) a.setBankAccountNo(trimOrNull(in.getBankAccountNo()));
        a.setDeptId(in.getDeptId());
        a.setDefaultMethodId(in.getDefaultMethodId());
        if (in.getBankLineNo() != null) a.setBankLineNo(trimOrNull(in.getBankLineNo()));
        if (in.getCurrency() != null && !in.getCurrency().isBlank()) a.setCurrency(in.getCurrency().trim().toUpperCase());
        if (in.getIsDefault() != null) a.setIsDefault(in.getIsDefault());
        if (in.getRemark() != null) a.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) a.setStatus(normalizeStatus(in.getStatus()));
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
                        .orderByAsc(MstDepartment::getId))
                .stream()
                .filter(row -> dataScopeService.departmentAllowed(row.getId()))
                .toList();
    }

    @Transactional
    public MstDepartment createDepartment(String deptCode, String deptName, Long parentId) {
        return createDepartmentFull(deptCode, deptName, parentId, null, null);
    }

    @Transactional
    public MstDepartment createDepartmentFull(String deptCode, String deptName, Long parentId, Long managerEmpId, String remark) {
        TenantContext ctx = TenantContextHolder.require();
        dataScopeService.assertCanCreateDepartment();
        if (parentId != null && parentId != 0L) {
            dataScopeService.assertDepartment(parentId);
        }
        if (managerEmpId != null) {
            dataScopeService.assertEmployeeAccessible(managerEmpId);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstDepartment d = new MstDepartment();
        d.setTenantId(ctx.tenantId());
        d.setBookId(ctx.bookId());
        d.setParentId(parentId == null ? 0L : parentId);
        d.setDeptCode(deptCode != null && !deptCode.isBlank()
                ? deptCode.trim().toUpperCase()
                : nextSimpleCode("DEPT", departmentMapper.selectCount(new LambdaQueryWrapper<MstDepartment>().eq(MstDepartment::getBookId, ctx.bookId()))));
        d.setDeptName(deptName.trim());
        d.setManagerEmpId(managerEmpId);
        d.setRemark(trimOrNull(remark));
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

    @Transactional
    public MstDepartment updateDepartment(Long id, String deptName, String status) {
        return updateDepartmentFull(id, deptName, null, null, null, status);
    }

    @Transactional
    public MstDepartment updateDepartmentFull(Long id, String deptName, Long parentId, Long managerEmpId, String remark, String status) {
        TenantContext ctx = TenantContextHolder.require();
        MstDepartment d = departmentMapper.selectOne(new LambdaQueryWrapper<MstDepartment>()
                .eq(MstDepartment::getBookId, ctx.bookId()).eq(MstDepartment::getId, id));
        if (d == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "部门不存在");
        dataScopeService.assertDepartment(d.getId());
        if (parentId != null && parentId != 0L && !parentId.equals(id)) {
            dataScopeService.assertDepartment(parentId);
        }
        if (managerEmpId != null) {
            dataScopeService.assertEmployeeAccessible(managerEmpId);
        }
        if (deptName != null && !deptName.isBlank()) d.setDeptName(deptName.trim());
        if (parentId != null && !parentId.equals(id)) d.setParentId(parentId);
        d.setManagerEmpId(managerEmpId);
        if (remark != null) d.setRemark(trimOrNull(remark));
        if (status != null && !status.isBlank()) d.setStatus(normalizeStatus(status));
        d.setUpdatedBy(ctx.memberId());
        d.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        departmentMapper.updateById(d);
        return d;
    }

    public List<MstEmployee> listEmployees() {
        TenantContext ctx = TenantContextHolder.require();
        return employeeMapper.selectList(new LambdaQueryWrapper<MstEmployee>()
                        .eq(MstEmployee::getBookId, ctx.bookId())
                        .orderByAsc(MstEmployee::getId))
                .stream()
                .filter(row -> dataScopeService.employeeVisible(row.getId(), row.getDeptId(), Boolean.TRUE.equals(row.getIsSalesman())))
                .toList();
    }

    public void maskEmployeesForRead(List<MstEmployee> rows) {
        if (rows == null || TenantContextHolder.require().canViewContactMobile()) {
            return;
        }
        for (MstEmployee row : rows) {
            row.setMobile(SensitiveMasks.mobile(row.getMobile()));
            row.setPhone(SensitiveMasks.mobile(row.getPhone()));
            row.setIdCardNo(SensitiveMasks.idCard(row.getIdCardNo()));
        }
    }

    public MstEmployee maskEmployeeForRead(MstEmployee row) {
        if (row != null) {
            maskEmployeesForRead(List.of(row));
        }
        return row;
    }

    @Transactional
    public MstEmployee createEmployee(String empCode, String empName, Long deptId, String mobile, Boolean isSalesman) {
        MstEmployee in = new MstEmployee();
        in.setEmpCode(empCode);
        in.setEmpName(empName);
        in.setDeptId(deptId);
        in.setMobile(mobile);
        in.setIsSalesman(isSalesman);
        return createEmployeeEntity(in);
    }

    @Transactional
    public MstEmployee createEmployeeEntity(MstEmployee in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long deptId = in.getDeptId();
        if (deptId == null) {
            MstDepartment first = listDepartments().stream().findFirst().orElse(null);
            deptId = first != null ? first.getId() : null;
        }
        boolean salesman = !Boolean.FALSE.equals(in.getIsSalesman());
        dataScopeService.assertCanCreateEmployee(deptId, salesman);
        if (deptId == null) {
            deptId = 0L;
        }
        if (in.getDefaultWarehouseId() != null) {
            dataScopeService.assertWarehouse(in.getDefaultWarehouseId());
        }
        MstEmployee e = new MstEmployee();
        e.setTenantId(ctx.tenantId());
        e.setBookId(ctx.bookId());
        e.setEmpCode(in.getEmpCode() != null && !in.getEmpCode().isBlank()
                ? in.getEmpCode().trim().toUpperCase()
                : codeGeneratorService.nextCode("MASTER", "EMPLOYEE", LocalDate.now(ZoneOffset.UTC)));
        e.setEmpName(in.getEmpName().trim());
        e.setGender(in.getGender() == null || in.getGender().isBlank() ? "UNKNOWN" : in.getGender().trim().toUpperCase());
        e.setDeptId(deptId);
        e.setPosition(trimOrNull(in.getPosition()));
        e.setMobile(trimOrNull(in.getMobile()));
        e.setPhone(trimOrNull(in.getPhone()));
        e.setEmail(trimOrNull(in.getEmail()));
        e.setIdCardNo(trimOrNull(in.getIdCardNo()));
        e.setWechatNo(trimOrNull(in.getWechatNo()));
        e.setHireDate(in.getHireDate());
        e.setLeaveDate(in.getLeaveDate());
        e.setDefaultWarehouseId(in.getDefaultWarehouseId());
        e.setIsSalesman(salesman);
        e.setUserType(in.getUserType() == null || in.getUserType().isBlank() ? "标准用户" : in.getUserType().trim());
        e.setIsAuthorized(Boolean.TRUE.equals(in.getIsAuthorized()));
        e.setRemark(trimOrNull(in.getRemark()));
        e.setExtJson(trimOrNull(in.getExtJson()));
        e.setStatus(in.getStatus() == null ? "ENABLED" : normalizeStatus(in.getStatus()));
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

    @Transactional
    public MstEmployee updateEmployee(Long id, String empName, Long deptId, String mobile, Boolean isSalesman, String status) {
        MstEmployee in = new MstEmployee();
        in.setEmpName(empName);
        in.setDeptId(deptId);
        in.setMobile(mobile);
        in.setIsSalesman(isSalesman);
        in.setStatus(status);
        return updateEmployeeEntity(id, in);
    }

    @Transactional
    public MstEmployee updateEmployeeEntity(Long id, MstEmployee in) {
        TenantContext ctx = TenantContextHolder.require();
        MstEmployee e = employeeMapper.selectOne(new LambdaQueryWrapper<MstEmployee>()
                .eq(MstEmployee::getBookId, ctx.bookId()).eq(MstEmployee::getId, id));
        if (e == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "员工不存在");
        if (!dataScopeService.employeeVisible(e.getId(), e.getDeptId(), Boolean.TRUE.equals(e.getIsSalesman()))) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "无权访问该员工数据");
        }
        if (in.getEmpName() != null && !in.getEmpName().isBlank()) e.setEmpName(in.getEmpName().trim());
        if (in.getGender() != null && !in.getGender().isBlank()) e.setGender(in.getGender().trim().toUpperCase());
        if (in.getDeptId() != null) e.setDeptId(in.getDeptId());
        if (in.getPosition() != null) e.setPosition(trimOrNull(in.getPosition()));
        if (in.getMobile() != null) e.setMobile(trimOrNull(in.getMobile()));
        if (in.getPhone() != null) e.setPhone(trimOrNull(in.getPhone()));
        if (in.getEmail() != null) e.setEmail(trimOrNull(in.getEmail()));
        if (in.getIdCardNo() != null) e.setIdCardNo(trimOrNull(in.getIdCardNo()));
        if (in.getWechatNo() != null) e.setWechatNo(trimOrNull(in.getWechatNo()));
        e.setHireDate(in.getHireDate());
        e.setLeaveDate(in.getLeaveDate());
        e.setDefaultWarehouseId(in.getDefaultWarehouseId());
        if (in.getIsSalesman() != null) e.setIsSalesman(in.getIsSalesman());
        if (in.getUserType() != null && !in.getUserType().isBlank()) e.setUserType(in.getUserType().trim());
        if (in.getIsAuthorized() != null) e.setIsAuthorized(in.getIsAuthorized());
        if (in.getRemark() != null) e.setRemark(trimOrNull(in.getRemark()));
        if (in.getExtJson() != null) e.setExtJson(trimOrNull(in.getExtJson()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) e.setStatus(normalizeStatus(in.getStatus()));
        if (!dataScopeService.employeeVisible(e.getId(), e.getDeptId(), Boolean.TRUE.equals(e.getIsSalesman()))) {
            throw new BizException(ErrorCode.AUTH_FORBIDDEN, "调整后的员工不在数据权限范围内");
        }
        if (e.getDefaultWarehouseId() != null) {
            dataScopeService.assertWarehouse(e.getDefaultWarehouseId());
        }
        e.setUpdatedBy(ctx.memberId());
        e.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        employeeMapper.updateById(e);
        return e;
    }

    // ==================== 供跨模块解析档案编码 ====================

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
                .filter(row -> dataScopeService.partnerVisible(row.getId(), row.getDeptId(), row.getSalesmanId()))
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
                .filter(row -> dataScopeService.partnerVisible(row.getId(), row.getDeptId(), row.getSalesmanId()))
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
            sku.setLastPurchasePrice(null);
        }
        if (!ctx.canViewInventoryCost()) {
            sku.setRefCost(null);
        }
        return sku;
    }

    private MstPartner applyPartnerMask(MstPartner partner, TenantContext ctx) {
        if (!ctx.canViewContactMobile()) {
            partner.setContactMobile(SensitiveMasks.mobile(partner.getContactMobile()));
            partner.setReceiverMobile(SensitiveMasks.mobile(partner.getReceiverMobile()));
            partner.setInvoicePhone(SensitiveMasks.mobile(partner.getInvoicePhone()));
            partner.setBankAccountNo(SensitiveMasks.bankAccount(partner.getBankAccountNo()));
        }
        return partner;
    }

    private String normalizeStatus(String status) {
        String s = status.trim().toUpperCase();
        return "ACTIVE".equals(s) ? "ENABLED" : s;
    }

    private String nextSimpleCode(String prefix, Long count) {
        long seq = (count == null ? 0L : count) + 1L;
        return prefix + String.format("%03d", seq);
    }

    private String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
