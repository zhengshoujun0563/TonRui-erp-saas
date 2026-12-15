package com.tonrui.erp.master.controller;

import com.tonrui.erp.common.api.ApiResponse;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.master.entity.MstSku;
import com.tonrui.erp.master.entity.MstSkuCategory;
import com.tonrui.erp.master.entity.MstUnit;
import com.tonrui.erp.master.entity.MstWarehouse;
import com.tonrui.erp.master.service.MasterDataService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class MasterDataController {

    private final MasterDataService masterDataService;

    public MasterDataController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    public record SkuSaveRequest(
            String skuCode,
            @NotBlank(message = "商品名称不能为空") String skuName,
            String spec,
            String barcode,
            @NotNull(message = "商品分类不能为空") Long categoryId,
            @NotNull(message = "基本单位不能为空") Long baseUnitId,
            BigDecimal refPurchasePrice,
            BigDecimal refSalePrice,
            BigDecimal taxRate,
            Integer version
    ) {}

    @GetMapping("/skus")
    @PreAuthorize("hasAuthority('master:sku:view')")
    public ApiResponse<PageResult<MstSku>> pageSkus(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(masterDataService.pageSkus(page, size, keyword, categoryId, status));
    }

    @GetMapping("/skus/{id}")
    @PreAuthorize("hasAuthority('master:sku:view')")
    public ApiResponse<MstSku> getSku(@PathVariable Long id) {
        return ApiResponse.ok(masterDataService.getSkuById(id));
    }

    @PostMapping("/skus")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSku> createSku(@Valid @RequestBody SkuSaveRequest req) {
        return ApiResponse.ok(masterDataService.createSku(
                req.skuCode(), req.skuName(), req.spec(), req.barcode(),
                req.categoryId(), req.baseUnitId(), req.refPurchasePrice(),
                req.refSalePrice(), req.taxRate()
        ));
    }

    @PutMapping("/skus/{id}")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSku> updateSku(@PathVariable Long id, @Valid @RequestBody SkuSaveRequest req) {
        return ApiResponse.ok(masterDataService.updateSku(
                id, req.skuName(), req.spec(), req.barcode(),
                req.categoryId(), req.baseUnitId(), req.refPurchasePrice(),
                req.refSalePrice(), req.taxRate(), req.version()
        ));
    }

    @PostMapping("/skus/{id}/disable")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<Void> disableSku(@PathVariable Long id) {
        masterDataService.disableSku(id);
        return ApiResponse.ok();
    }

    @GetMapping("/warehouses")
    public ApiResponse<List<MstWarehouse>> listWarehouses() {
        return ApiResponse.ok(masterDataService.listWarehouses());
    }

    @GetMapping("/units")
    public ApiResponse<List<MstUnit>> listUnits() {
        return ApiResponse.ok(masterDataService.listUnits());
    }

    @GetMapping("/sku-categories")
    public ApiResponse<List<MstSkuCategory>> listCategories() {
        return ApiResponse.ok(masterDataService.listCategories());
    }
}
