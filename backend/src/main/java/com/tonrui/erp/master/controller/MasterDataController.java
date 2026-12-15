package com.tonrui.erp.master.controller;

import com.tonrui.erp.common.api.ApiResponse;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.master.entity.*;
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

    public record PartnerSaveRequest(
            String partnerCode,
            @NotBlank(message = "往来单位名称不能为空") String partnerName,
            String partnerRole,
            String contactName,
            String contactMobile,
            String address,
            Long deptId,
            Long salesmanId,
            String customerLevelEnum,
            String paymentTermEnum,
            BigDecimal creditLimit,
            String taxNo,
            String remark,
            Integer version
    ) {}

    public record WarehouseReq(@NotBlank String warehouseCode, @NotBlank String warehouseName, String address, Boolean isDefault) {}
    public record WarehouseUpdateReq(String warehouseName, String address, String status) {}
    public record UnitReq(@NotBlank String unitName, Integer decimalScale) {}
    public record CategoryReq(@NotBlank String categoryCode, @NotBlank String categoryName, Long parentId) {}
    public record AccountReq(@NotBlank String accountCode, @NotBlank String accountName, String accountType, String bankName, String bankAccountNo) {}
    public record AccountUpdateReq(String accountName, String bankName, String bankAccountNo, String status) {}
    public record DeptReq(@NotBlank String deptCode, @NotBlank String deptName, Long parentId) {}
    public record EmpReq(@NotBlank String empCode, @NotBlank String empName, @NotNull Long deptId, String mobile, Boolean isSalesman) {}

    // ---------- 商品 ----------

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

    // ---------- 客户 / 供应商往来单位 ----------

    @GetMapping("/partners")
    @PreAuthorize("hasAuthority('master:partner:view')")
    public ApiResponse<PageResult<MstPartner>> pagePartners(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(masterDataService.pagePartners(page, size, role, keyword, status));
    }

    @PostMapping("/partners")
    @PreAuthorize("hasAuthority('master:partner:write')")
    public ApiResponse<MstPartner> createPartner(@Valid @RequestBody PartnerSaveRequest req) {
        return ApiResponse.ok(masterDataService.createPartner(
                req.partnerCode(), req.partnerName(), req.partnerRole(),
                req.contactName(), req.contactMobile(), req.address(),
                req.deptId(), req.salesmanId(), req.customerLevelEnum(),
                req.paymentTermEnum(), req.creditLimit(), req.taxNo(), req.remark()));
    }

    @PutMapping("/partners/{id}")
    @PreAuthorize("hasAuthority('master:partner:write')")
    public ApiResponse<MstPartner> updatePartner(@PathVariable Long id, @Valid @RequestBody PartnerSaveRequest req) {
        return ApiResponse.ok(masterDataService.updatePartner(
                id, req.partnerName(), req.partnerRole(),
                req.contactName(), req.contactMobile(), req.address(),
                req.deptId(), req.salesmanId(), req.customerLevelEnum(),
                req.paymentTermEnum(), req.creditLimit(), req.taxNo(), req.remark(), req.version()));
    }

    @PostMapping("/partners/{id}/disable")
    @PreAuthorize("hasAuthority('master:partner:write')")
    public ApiResponse<Void> disablePartner(@PathVariable Long id) {
        masterDataService.togglePartnerStatus(id, false);
        return ApiResponse.ok();
    }

    @PostMapping("/partners/{id}/enable")
    @PreAuthorize("hasAuthority('master:partner:write')")
    public ApiResponse<Void> enablePartner(@PathVariable Long id) {
        masterDataService.togglePartnerStatus(id, true);
        return ApiResponse.ok();
    }

    // ---------- 仓库 / 单位 / 分类 ----------

    @GetMapping("/warehouses")
    public ApiResponse<List<MstWarehouse>> listWarehouses(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.ok(masterDataService.listWarehouses(includeDisabled));
    }

    @PostMapping("/warehouses")
    @PreAuthorize("hasAuthority('master:warehouse:write')")
    public ApiResponse<MstWarehouse> createWarehouse(@Valid @RequestBody WarehouseReq req) {
        return ApiResponse.ok(masterDataService.createWarehouse(req.warehouseCode(), req.warehouseName(), req.address(), req.isDefault()));
    }

    @PutMapping("/warehouses/{id}")
    @PreAuthorize("hasAuthority('master:warehouse:write')")
    public ApiResponse<MstWarehouse> updateWarehouse(@PathVariable Long id, @RequestBody WarehouseUpdateReq req) {
        return ApiResponse.ok(masterDataService.updateWarehouse(id, req.warehouseName(), req.address(), req.status()));
    }

    @GetMapping("/units")
    public ApiResponse<List<MstUnit>> listUnits(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.ok(masterDataService.listUnits(includeDisabled));
    }

    @PostMapping("/units")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstUnit> createUnit(@Valid @RequestBody UnitReq req) {
        return ApiResponse.ok(masterDataService.createUnit(req.unitName(), req.decimalScale()));
    }

    @GetMapping("/sku-categories")
    public ApiResponse<List<MstSkuCategory>> listCategories() {
        return ApiResponse.ok(masterDataService.listCategories());
    }

    @PostMapping("/sku-categories")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSkuCategory> createCategory(@Valid @RequestBody CategoryReq req) {
        return ApiResponse.ok(masterDataService.createCategory(req.categoryCode(), req.categoryName(), req.parentId()));
    }

    // ---------- 结算方式 & 结算账户 ----------

    @GetMapping("/settlement-methods")
    public ApiResponse<List<MstSettlementMethod>> listSettlementMethods() {
        return ApiResponse.ok(masterDataService.listSettlementMethods());
    }

    @GetMapping("/accounts")
    public ApiResponse<List<MstAccount>> listAccounts(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.ok(masterDataService.listAccounts(includeDisabled));
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstAccount> createAccount(@Valid @RequestBody AccountReq req) {
        return ApiResponse.ok(masterDataService.createAccount(
                req.accountCode(), req.accountName(), req.accountType(), req.bankName(), req.bankAccountNo()));
    }

    @PutMapping("/accounts/{id}")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstAccount> updateAccount(@PathVariable Long id, @RequestBody AccountUpdateReq req) {
        return ApiResponse.ok(masterDataService.updateAccount(
                id, req.accountName(), req.bankName(), req.bankAccountNo(), req.status()));
    }

    // ---------- 部门 & 员工 ----------

    @GetMapping("/departments")
    public ApiResponse<List<MstDepartment>> listDepartments() {
        return ApiResponse.ok(masterDataService.listDepartments());
    }

    @PostMapping("/departments")
    @PreAuthorize("hasAuthority('master:org:write')")
    public ApiResponse<MstDepartment> createDepartment(@Valid @RequestBody DeptReq req) {
        return ApiResponse.ok(masterDataService.createDepartment(req.deptCode(), req.deptName(), req.parentId()));
    }

    @GetMapping("/employees")
    public ApiResponse<List<MstEmployee>> listEmployees() {
        return ApiResponse.ok(masterDataService.listEmployees());
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAuthority('master:org:write')")
    public ApiResponse<MstEmployee> createEmployee(@Valid @RequestBody EmpReq req) {
        return ApiResponse.ok(masterDataService.createEmployee(
                req.empCode(), req.empName(), req.deptId(), req.mobile(), req.isSalesman()));
    }
}
