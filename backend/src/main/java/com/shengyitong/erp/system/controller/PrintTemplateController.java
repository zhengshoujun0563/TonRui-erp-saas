package com.shengyitong.erp.system.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.system.entity.SysPrintTemplate;
import com.shengyitong.erp.system.service.PrintTemplateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/system/print-templates")
public class PrintTemplateController {

    private final PrintTemplateService printTemplateService;

    public PrintTemplateController(PrintTemplateService printTemplateService) {
        this.printTemplateService = printTemplateService;
    }

    public record SavePrintTemplateReq(
            String docType,
            @NotBlank String templateName,
            String paperType,
            String orientation,
            BigDecimal paperWidthMm,
            BigDecimal paperHeightMm,
            BigDecimal marginTopMm,
            BigDecimal marginBottomMm,
            BigDecimal marginLeftMm,
            BigDecimal marginRightMm,
            Boolean isDefault,
            String designJson
    ) {}

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> catalog() {
        return ApiResponse.ok(printTemplateService.getCatalog());
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<SysPrintTemplate>> list(@RequestParam String docType) {
        return ApiResponse.ok(printTemplateService.listByDocType(docType));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<SysPrintTemplate> create(@Valid @RequestBody SavePrintTemplateReq req) {
        return ApiResponse.ok(printTemplateService.create(
                req.docType(), req.templateName(), req.paperType(), req.orientation(),
                req.paperWidthMm(), req.paperHeightMm(),
                req.marginTopMm(), req.marginBottomMm(),
                req.marginLeftMm(), req.marginRightMm(),
                req.isDefault(), req.designJson()
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<SysPrintTemplate> update(@PathVariable Long id, @Valid @RequestBody SavePrintTemplateReq req) {
        return ApiResponse.ok(printTemplateService.update(
                id, req.templateName(), req.paperType(), req.orientation(),
                req.paperWidthMm(), req.paperHeightMm(),
                req.marginTopMm(), req.marginBottomMm(),
                req.marginLeftMm(), req.marginRightMm(),
                req.isDefault(), req.designJson()
        ));
    }

    @PostMapping("/{id}/set-default")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<SysPrintTemplate> setDefault(@PathVariable Long id) {
        return ApiResponse.ok(printTemplateService.setDefault(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        printTemplateService.delete(id);
        return ApiResponse.ok(null);
    }
}
