package com.shengyitong.erp.master.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.master.entity.*;
import com.shengyitong.erp.master.service.ExtendedMasterDataService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ExtendedMasterDataController {

    private final ExtendedMasterDataService service;

    public ExtendedMasterDataController(ExtendedMasterDataService service) {
        this.service = service;
    }

    @GetMapping("/projects")
    public ApiResponse<List<MstProject>> listProjects(
            @RequestParam(defaultValue = "false") boolean includeDisabled,
            @RequestParam(required = false) String categoryName,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listProjects(includeDisabled, categoryName, keyword));
    }

    @PostMapping("/projects")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstProject> createProject(@RequestBody MstProject req) {
        if (req.getProjectName() == null || req.getProjectName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "项目名称不能为空");
        }
        return ApiResponse.ok(service.createProject(req));
    }

    @PutMapping("/projects/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstProject> updateProject(@PathVariable Long id, @RequestBody MstProject req) {
        return ApiResponse.ok(service.updateProject(id, req));
    }

    @GetMapping("/regions")
    public ApiResponse<List<MstRegion>> listRegions(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listRegions(keyword));
    }

    @PostMapping("/regions")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstRegion> createRegion(@RequestBody MstRegion req) {
        if (req.getRegionName() == null || req.getRegionName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "地区名称不能为空");
        }
        return ApiResponse.ok(service.createRegion(req));
    }

    @PutMapping("/regions/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstRegion> updateRegion(@PathVariable Long id, @RequestBody MstRegion req) {
        return ApiResponse.ok(service.updateRegion(id, req));
    }

    @GetMapping("/brands")
    public ApiResponse<List<MstBrand>> listBrands(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listBrands(keyword));
    }

    @PostMapping("/brands")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstBrand> createBrand(@RequestBody MstBrand req) {
        if (req.getBrandName() == null || req.getBrandName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "品牌名称不能为空");
        }
        return ApiResponse.ok(service.createBrand(req));
    }

    @PutMapping("/brands/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstBrand> updateBrand(@PathVariable Long id, @RequestBody MstBrand req) {
        return ApiResponse.ok(service.updateBrand(id, req));
    }

    @GetMapping("/income-types")
    public ApiResponse<List<MstIncomeType>> listIncomeTypes(
            @RequestParam(defaultValue = "false") boolean includeDisabled,
            @RequestParam(required = false) String categoryName,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listIncomeTypes(includeDisabled, categoryName, keyword));
    }

    @PostMapping("/income-types")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstIncomeType> createIncomeType(@RequestBody MstIncomeType req) {
        if (req.getIncomeName() == null || req.getIncomeName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "收入名称不能为空");
        }
        return ApiResponse.ok(service.createIncomeType(req));
    }

    @PutMapping("/income-types/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstIncomeType> updateIncomeType(@PathVariable Long id, @RequestBody MstIncomeType req) {
        return ApiResponse.ok(service.updateIncomeType(id, req));
    }

    @GetMapping("/expense-types")
    public ApiResponse<List<MstExpenseType>> listExpenseTypes(
            @RequestParam(defaultValue = "false") boolean includeDisabled,
            @RequestParam(required = false) String categoryName,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listExpenseTypes(includeDisabled, categoryName, keyword));
    }

    @PostMapping("/expense-types")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstExpenseType> createExpenseType(@RequestBody MstExpenseType req) {
        if (req.getExpenseName() == null || req.getExpenseName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "费用名称不能为空");
        }
        return ApiResponse.ok(service.createExpenseType(req));
    }

    @PutMapping("/expense-types/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstExpenseType> updateExpenseType(@PathVariable Long id, @RequestBody MstExpenseType req) {
        return ApiResponse.ok(service.updateExpenseType(id, req));
    }

    @GetMapping("/partner-sku-codes")
    public ApiResponse<List<MstPartnerSkuCode>> listPartnerSkuCodes(@RequestParam(required = false) String mode) {
        return ApiResponse.ok(service.listPartnerSkuCodes(mode));
    }

    @PostMapping("/partner-sku-codes")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstPartnerSkuCode> savePartnerSkuCode(@RequestBody MstPartnerSkuCode req) {
        if (req.getSkuId() == null || req.getPartnerSkuCode() == null || req.getPartnerSkuCode().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "商品与对方商品编码不能为空");
        }
        return ApiResponse.ok(service.savePartnerSkuCode(req));
    }

    @PutMapping("/partner-sku-codes/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstPartnerSkuCode> updatePartnerSkuCode(@PathVariable Long id, @RequestBody MstPartnerSkuCode req) {
        return ApiResponse.ok(service.updatePartnerSkuCode(id, req));
    }

    @DeleteMapping("/partner-sku-codes/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> deletePartnerSkuCode(@PathVariable Long id) {
        service.deletePartnerSkuCode(id);
        return ApiResponse.ok();
    }

    @GetMapping("/logistics-branches")
    public ApiResponse<List<MstLogisticsBranch>> listLogisticsBranches(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listLogisticsBranches(keyword));
    }

    @PostMapping("/logistics-branches")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstLogisticsBranch> createLogisticsBranch(@RequestBody MstLogisticsBranch req) {
        if (req.getBranchName() == null || req.getBranchName().isBlank()
                || req.getCompanyName() == null || req.getCompanyName().isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "快递网点与快递公司不能为空");
        }
        return ApiResponse.ok(service.createLogisticsBranch(req));
    }

    @PutMapping("/logistics-branches/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MstLogisticsBranch> updateLogisticsBranch(@PathVariable Long id, @RequestBody MstLogisticsBranch req) {
        return ApiResponse.ok(service.updateLogisticsBranch(id, req));
    }

    @DeleteMapping("/logistics-branches/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> deleteLogisticsBranch(@PathVariable Long id) {
        service.deleteLogisticsBranch(id);
        return ApiResponse.ok();
    }
}
