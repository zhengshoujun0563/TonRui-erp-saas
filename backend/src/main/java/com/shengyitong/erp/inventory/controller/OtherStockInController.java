package com.shengyitong.erp.inventory.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.inventory.entity.InvOtherIn;
import com.shengyitong.erp.inventory.entity.InvStockBalance;
import com.shengyitong.erp.inventory.service.OtherStockInService;
import com.shengyitong.erp.inventory.service.StockLedgerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class OtherStockInController {

    private final OtherStockInService otherStockInService;
    private final StockLedgerService stockLedgerService;

    public OtherStockInController(OtherStockInService otherStockInService, StockLedgerService stockLedgerService) {
        this.otherStockInService = otherStockInService;
        this.stockLedgerService = stockLedgerService;
    }

    public record LineReq(
            Long warehouseId,
            @NotNull Long skuId,
            @NotNull Long unitId,
            @NotNull BigDecimal qty,
            @NotNull BigDecimal unitCost,
            String remark,
            String extJson
    ) {}

    public record CreateReq(
            String docNo,
            @NotNull LocalDate bizDate,
            @NotNull Long warehouseId,
            @NotBlank String reasonEnumCode,
            Long handlerId,
            String remark,
            Integer version,
            Integer templateVersion,
            String extJson,
            @NotEmpty List<@Valid LineReq> lines
    ) {}

    @GetMapping("/other-stock-ins")
    @PreAuthorize("hasAuthority('inv:other_in:view')")
    public ApiResponse<PageResult<InvOtherIn>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(otherStockInService.page(page, size, status));
    }

    @GetMapping("/other-stock-ins/{id}")
    @PreAuthorize("hasAuthority('inv:other_in:view')")
    public ApiResponse<OtherStockInService.DocDetail> getDetail(@PathVariable Long id) {
        return ApiResponse.ok(otherStockInService.getDetail(id));
    }

    @PostMapping("/other-stock-ins")
    @PreAuthorize("hasAuthority('inv:other_in:write')")
    public ApiResponse<OtherStockInService.DocDetail> createDraft(@Valid @RequestBody CreateReq req) {
        List<OtherStockInService.LineInput> lines = req.lines().stream()
                .map(l -> new OtherStockInService.LineInput(l.warehouseId(), l.skuId(), l.unitId(), l.qty(), l.unitCost(), l.remark(), l.extJson()))
                .toList();
        return ApiResponse.ok(otherStockInService.createDraft(new OtherStockInService.CreateInput(
                req.docNo(), req.bizDate(), req.warehouseId(), req.reasonEnumCode(),
                req.handlerId(), req.remark(), req.version(), lines, req.templateVersion(), req.extJson())));
    }

    @DeleteMapping("/other-stock-ins/{id}")
    @PreAuthorize("hasAuthority('inv:other_in:write')")
    public ApiResponse<Void> deleteDraft(@PathVariable Long id) {
        otherStockInService.deleteDraftToRecycleBin(id);
        return ApiResponse.ok();
    }

    @PostMapping("/other-stock-ins/{id}/submit")
    @PreAuthorize("hasAuthority('inv:other_in:write')")
    public ApiResponse<OtherStockInService.DocDetail> submit(
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        String key = (idemKey == null || idemKey.isBlank()) ? "SUBMIT_" + id + "_" + System.nanoTime() : idemKey;
        return ApiResponse.ok(otherStockInService.submit(id, key));
    }

    @PostMapping("/other-stock-ins/{id}/post")
    @PreAuthorize("hasAuthority('inv:other_in:post')")
    public ApiResponse<OtherStockInService.DocDetail> post(
            @PathVariable Long id,
            @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(otherStockInService.post(id, idemKey));
    }

    @PostMapping("/other-stock-ins/{id}/unpost")
    @PreAuthorize("hasAuthority('inv:other_in:unpost')")
    public ApiResponse<OtherStockInService.DocDetail> unpost(
            @PathVariable Long id,
            @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(otherStockInService.unpost(id, idemKey));
    }

    @GetMapping("/stock-balances")
    @PreAuthorize("hasAnyAuthority('inv:stock:view','inv:other_in:view')")
    public ApiResponse<List<InvStockBalance>> stockBalances() {
        return ApiResponse.ok(stockLedgerService.listBalances());
    }
}
