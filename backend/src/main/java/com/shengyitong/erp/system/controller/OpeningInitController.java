package com.shengyitong.erp.system.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.finance.entity.FinAccountBalance;
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.entity.FinPartnerBalance;
import com.shengyitong.erp.finance.service.FinanceOpeningLedgerService;
import com.shengyitong.erp.system.entity.SysInitCash;
import com.shengyitong.erp.system.entity.SysInitInventory;
import com.shengyitong.erp.system.entity.SysInitPartner;
import com.shengyitong.erp.system.service.OpeningInitService;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/system/init")
public class OpeningInitController {

    private final OpeningInitService openingInitService;
    private final FinanceOpeningLedgerService financeOpeningLedgerService;

    public OpeningInitController(OpeningInitService openingInitService,
                                 FinanceOpeningLedgerService financeOpeningLedgerService) {
        this.openingInitService = openingInitService;
        this.financeOpeningLedgerService = financeOpeningLedgerService;
    }

    public record EnableReq(@NotNull LocalDate initCutoffDate) {}

    @GetMapping("/inventory")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<SysInitInventory>> listInitInventory() {
        List<SysInitInventory> rows = openingInitService.listInitInventory();
        openingInitService.maskInitInventoryCosts(rows);
        return ApiResponse.ok(rows);
    }

    @PutMapping("/inventory")
    @PreAuthorize("hasAuthority('system:init:write')")
    public ApiResponse<List<SysInitInventory>> saveInitInventory(@RequestBody List<OpeningInitService.InitInventoryItem> items) {
        return ApiResponse.ok(openingInitService.saveInitInventory(items));
    }

    @GetMapping("/partner")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<SysInitPartner>> listInitPartner() {
        return ApiResponse.ok(openingInitService.listInitPartner());
    }

    @PutMapping("/partner")
    @PreAuthorize("hasAuthority('system:init:write')")
    public ApiResponse<List<SysInitPartner>> saveInitPartner(@RequestBody List<OpeningInitService.InitPartnerItem> items) {
        return ApiResponse.ok(openingInitService.saveInitPartner(items));
    }

    @GetMapping("/cash")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<SysInitCash>> listInitCash() {
        return ApiResponse.ok(openingInitService.listInitCash());
    }

    @PutMapping("/cash")
    @PreAuthorize("hasAuthority('system:init:write')")
    public ApiResponse<List<SysInitCash>> saveInitCash(@RequestBody List<OpeningInitService.InitCashItem> items) {
        return ApiResponse.ok(openingInitService.saveInitCash(items));
    }

    @GetMapping("/template/{initType}")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ResponseEntity<byte[]> downloadTemplate(@PathVariable String initType) {
        byte[] bytes = openingInitService.generateTemplate(initType);
        String filename = "init-" + initType.toLowerCase() + "-template.xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PostMapping(value = "/import/{initType}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('system:init:write')")
    public ResponseEntity<ApiResponse<OpeningInitService.ImportResult>> importExcel(
            @PathVariable String initType,
            @RequestPart("file") MultipartFile file) throws IOException {
        OpeningInitService.ImportResult result = openingInitService.importFromExcel(initType, file.getInputStream());
        if (!result.success()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(new ApiResponse<>("ERR_IMPORT_VALIDATION", "期初数据预校验未通过，整批已拒绝", result, null, java.util.UUID.randomUUID().toString()));
        }
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<OpeningInitService.TrialBalanceSummary> trialBalance() {
        return ApiResponse.ok(openingInitService.maskTrialCosts(openingInitService.getTrialBalance()));
    }

    @PostMapping("/enable")
    @PreAuthorize("hasAuthority('system:init:enable')")
    public ApiResponse<OpeningInitService.TrialBalanceSummary> enableBook(
            @RequestBody EnableReq req,
            @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(openingInitService.maskTrialCosts(openingInitService.enableBook(req.initCutoffDate(), idemKey)));
    }

    @GetMapping("/ledger-check/partner-balances")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<FinPartnerBalance>> listPartnerBalances() {
        return ApiResponse.ok(financeOpeningLedgerService.listPartnerBalances());
    }

    @GetMapping("/ledger-check/account-balances")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<FinAccountBalance>> listAccountBalances() {
        return ApiResponse.ok(financeOpeningLedgerService.listAccountBalances());
    }

    @GetMapping("/ledger-check/ar-ap-bills")
    @PreAuthorize("hasAuthority('system:init:view')")
    public ApiResponse<List<FinArApBill>> listArApBills() {
        return ApiResponse.ok(financeOpeningLedgerService.listArApBills());
    }
}
