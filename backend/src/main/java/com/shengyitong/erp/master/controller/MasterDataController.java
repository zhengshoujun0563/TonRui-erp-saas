package com.shengyitong.erp.master.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.master.entity.*;
import com.shengyitong.erp.master.service.MasterDataService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class MasterDataController {

    private final MasterDataService masterDataService;

    public MasterDataController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    public record BarcodeUpdateReq(String barcode, String auxBarcode, String barcodeType) {}
    public record CategoryReq(String categoryCode, String categoryName, Long parentId) {}
    public record DeptReq(String deptCode, String deptName, Long parentId, Long managerEmpId, String remark, String status) {}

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
    public ApiResponse<MstSku> createSku(@RequestBody MstSku req) {
        if (req.getSkuName() == null || req.getSkuName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "商品名称不能为空");
        }
        if (req.getBaseUnitId() == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "基本单位不能为空");
        }
        return ApiResponse.ok(masterDataService.createSkuEntity(req));
    }

    @PutMapping("/skus/{id}")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSku> updateSku(@PathVariable Long id, @RequestBody MstSku req) {
        if (req.getSkuName() == null || req.getSkuName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "商品名称不能为空");
        }
        return ApiResponse.ok(masterDataService.updateSkuEntity(id, req));
    }

    @PutMapping("/skus/{id}/barcode")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSku> updateSkuBarcode(@PathVariable Long id, @RequestBody BarcodeUpdateReq req) {
        return ApiResponse.ok(masterDataService.updateSkuBarcode(id, req.barcode(), req.auxBarcode(), req.barcodeType()));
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
    public ApiResponse<MstPartner> createPartner(@RequestBody MstPartner req) {
        if (req.getPartnerName() == null || req.getPartnerName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "往来单位名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createPartnerEntity(req));
    }

    @PutMapping("/partners/{id}")
    @PreAuthorize("hasAuthority('master:partner:write')")
    public ApiResponse<MstPartner> updatePartner(@PathVariable Long id, @RequestBody MstPartner req) {
        return ApiResponse.ok(masterDataService.updatePartnerEntity(id, req));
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
    @PreAuthorize("hasAuthority('master:warehouse:view')")
    public ApiResponse<List<MstWarehouse>> listWarehouses(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.ok(masterDataService.listWarehouses(includeDisabled));
    }

    @PostMapping("/warehouses")
    @PreAuthorize("hasAuthority('master:warehouse:write')")
    public ApiResponse<MstWarehouse> createWarehouse(@RequestBody MstWarehouse req) {
        if (req.getWarehouseName() == null || req.getWarehouseName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仓库名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createWarehouseEntity(req));
    }

    @PutMapping("/warehouses/{id}")
    @PreAuthorize("hasAuthority('master:warehouse:write')")
    public ApiResponse<MstWarehouse> updateWarehouse(@PathVariable Long id, @RequestBody MstWarehouse req) {
        return ApiResponse.ok(masterDataService.updateWarehouseEntity(id, req));
    }

    @GetMapping("/units")
    @PreAuthorize("hasAuthority('master:unit:view')")
    public ApiResponse<List<MstUnit>> listUnits(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.ok(masterDataService.listUnits(includeDisabled));
    }

    @PostMapping("/units")
    @PreAuthorize("hasAuthority('master:unit:write')")
    public ApiResponse<MstUnit> createUnit(@RequestBody MstUnit req) {
        if (req.getUnitName() == null || req.getUnitName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "计量单位名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createUnitEntity(req));
    }

    @PutMapping("/units/{id}")
    @PreAuthorize("hasAuthority('master:unit:write')")
    public ApiResponse<MstUnit> updateUnit(@PathVariable Long id, @RequestBody MstUnit req) {
        return ApiResponse.ok(masterDataService.updateUnitEntity(id, req));
    }

    @GetMapping("/sku-categories")
    public ApiResponse<List<MstSkuCategory>> listCategories() {
        return ApiResponse.ok(masterDataService.listCategories());
    }

    @PostMapping("/sku-categories")
    @PreAuthorize("hasAuthority('master:sku:write')")
    public ApiResponse<MstSkuCategory> createCategory(@RequestBody CategoryReq req) {
        if (req.categoryName() == null || req.categoryName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "分类名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createCategory(req.categoryCode(), req.categoryName(), req.parentId()));
    }

    // ---------- 结算方式 & 结算账户 ----------

    @GetMapping("/settlement-methods")
    @PreAuthorize("hasAnyAuthority('master:account:view','master:partner:view','master:sku:view')")
    public ApiResponse<List<MstSettlementMethod>> listSettlementMethods() {
        return ApiResponse.ok(masterDataService.listSettlementMethods());
    }

    @PostMapping("/settlement-methods")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstSettlementMethod> createSettlementMethod(@RequestBody MstSettlementMethod req) {
        if (req.getMethodName() == null || req.getMethodName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "结算方式名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createSettlementMethodEntity(req));
    }

    @PutMapping("/settlement-methods/{id}")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstSettlementMethod> updateSettlementMethod(@PathVariable Long id, @RequestBody MstSettlementMethod req) {
        return ApiResponse.ok(masterDataService.updateSettlementMethodEntity(id, req));
    }

    @GetMapping("/accounts")
    @PreAuthorize("hasAnyAuthority('master:account:view','master:partner:view','system:init:view')")
    public ApiResponse<List<MstAccount>> listAccounts(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        List<MstAccount> rows = masterDataService.listAccounts(includeDisabled);
        masterDataService.maskAccountsForRead(rows);
        return ApiResponse.ok(rows);
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstAccount> createAccount(@RequestBody MstAccount req) {
        if (req.getAccountName() == null || req.getAccountName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "账号名称不能为空");
        }
        return ApiResponse.ok(masterDataService.maskAccountForRead(masterDataService.createAccountEntity(req)));
    }

    @PutMapping("/accounts/{id}")
    @PreAuthorize("hasAuthority('master:account:write')")
    public ApiResponse<MstAccount> updateAccount(@PathVariable Long id, @RequestBody MstAccount req) {
        return ApiResponse.ok(masterDataService.maskAccountForRead(masterDataService.updateAccountEntity(id, req)));
    }

    // ---------- 部门 & 员工 ----------

    @GetMapping("/departments")
    @PreAuthorize("hasAnyAuthority('master:employee:view','master:partner:view','master:sku:view','master:warehouse:view')")
    public ApiResponse<List<MstDepartment>> listDepartments() {
        return ApiResponse.ok(masterDataService.listDepartments());
    }

    @PostMapping("/departments")
    @PreAuthorize("hasAuthority('master:employee:write')")
    public ApiResponse<MstDepartment> createDepartment(@RequestBody DeptReq req) {
        if (req.deptName() == null || req.deptName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "部门名称不能为空");
        }
        return ApiResponse.ok(masterDataService.createDepartmentFull(
                req.deptCode(), req.deptName(), req.parentId(), req.managerEmpId(), req.remark()));
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasAuthority('master:employee:write')")
    public ApiResponse<MstDepartment> updateDepartment(@PathVariable Long id, @RequestBody DeptReq req) {
        return ApiResponse.ok(masterDataService.updateDepartmentFull(
                id, req.deptName(), req.parentId(), req.managerEmpId(), req.remark(), req.status()));
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAnyAuthority('master:employee:view','master:partner:view','master:sku:view','master:warehouse:view')")
    public ApiResponse<List<MstEmployee>> listEmployees() {
        List<MstEmployee> rows = masterDataService.listEmployees();
        masterDataService.maskEmployeesForRead(rows);
        return ApiResponse.ok(rows);
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAuthority('master:employee:write')")
    public ApiResponse<MstEmployee> createEmployee(@RequestBody MstEmployee req) {
        if (req.getEmpName() == null || req.getEmpName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "员工姓名不能为空");
        }
        return ApiResponse.ok(masterDataService.maskEmployeeForRead(masterDataService.createEmployeeEntity(req)));
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAuthority('master:employee:write')")
    public ApiResponse<MstEmployee> updateEmployee(@PathVariable Long id, @RequestBody MstEmployee req) {
        return ApiResponse.ok(masterDataService.maskEmployeeForRead(masterDataService.updateEmployeeEntity(id, req)));
    }
}
