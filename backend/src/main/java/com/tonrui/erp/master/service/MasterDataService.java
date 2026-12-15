package com.tonrui.erp.master.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.master.entity.MstSku;
import com.tonrui.erp.master.entity.MstSkuCategory;
import com.tonrui.erp.master.entity.MstUnit;
import com.tonrui.erp.master.entity.MstWarehouse;
import com.tonrui.erp.master.mapper.MstSkuCategoryMapper;
import com.tonrui.erp.master.mapper.MstSkuMapper;
import com.tonrui.erp.master.mapper.MstUnitMapper;
import com.tonrui.erp.master.mapper.MstWarehouseMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class MasterDataService {

    private final MstSkuMapper skuMapper;
    private final MstWarehouseMapper warehouseMapper;
    private final MstUnitMapper unitMapper;
    private final MstSkuCategoryMapper categoryMapper;
    private final AuditLogService auditLogService;

    public MasterDataService(MstSkuMapper skuMapper,
                             MstWarehouseMapper warehouseMapper,
                             MstUnitMapper unitMapper,
                             MstSkuCategoryMapper categoryMapper,
                             AuditLogService auditLogService) {
        this.skuMapper = skuMapper;
        this.warehouseMapper = warehouseMapper;
        this.unitMapper = unitMapper;
        this.categoryMapper = categoryMapper;
        this.auditLogService = auditLogService;
    }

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
        List<MstSku> masked = result.getRecords().stream().map(s -> applyMask(s, ctx)).toList();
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
        return applyMask(sku, ctx);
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
                : "SP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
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
        skuMapper.insert(sku);

        auditLogService.append("MASTER", "CREATE", "SKU", sku.getId(), sku.getSkuCode(), null, sku);
        return applyMask(sku, ctx);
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

        int updated = skuMapper.updateById(existing);
        if (updated == 0) {
            throw new BizException(ErrorCode.ERR_OPTIMISTIC_LOCK);
        }
        auditLogService.append("MASTER", "UPDATE", "SKU", existing.getId(), existing.getSkuCode(), null, existing);
        return applyMask(existing, ctx);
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

    public List<MstWarehouse> listWarehouses() {
        TenantContext ctx = TenantContextHolder.require();
        return warehouseMapper.selectList(new LambdaQueryWrapper<MstWarehouse>()
                .eq(MstWarehouse::getBookId, ctx.bookId())
                .eq(MstWarehouse::getStatus, "ENABLED")
                .orderByAsc(MstWarehouse::getId));
    }

    public List<MstUnit> listUnits() {
        TenantContext ctx = TenantContextHolder.require();
        return unitMapper.selectList(new LambdaQueryWrapper<MstUnit>()
                .eq(MstUnit::getBookId, ctx.bookId())
                .eq(MstUnit::getStatus, "ENABLED")
                .orderByAsc(MstUnit::getId));
    }

    public List<MstSkuCategory> listCategories() {
        TenantContext ctx = TenantContextHolder.require();
        return categoryMapper.selectList(new LambdaQueryWrapper<MstSkuCategory>()
                .eq(MstSkuCategory::getBookId, ctx.bookId())
                .orderByAsc(MstSkuCategory::getSortOrder, MstSkuCategory::getId));
    }

    private BigDecimal scalePrice(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP) : val.setScale(6, RoundingMode.HALF_UP);
    }

    private MstSku applyMask(MstSku sku, TenantContext ctx) {
        if (!ctx.canViewPurchasePrice()) {
            sku.setRefPurchasePrice(null);
        }
        return sku;
    }
}
