package com.tonrui.erp.document.controller;

import com.tonrui.erp.common.api.ApiResponse;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.document.entity.DocRecycleIndex;
import com.tonrui.erp.document.service.RecycleBinService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recycle-bin")
public class RecycleBinController {

    private final RecycleBinService recycleBinService;

    public RecycleBinController(RecycleBinService recycleBinService) {
        this.recycleBinService = recycleBinService;
    }

    @GetMapping
    public ApiResponse<PageResult<DocRecycleIndex>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String moduleCode,
            @RequestParam(required = false) String docType) {
        return ApiResponse.ok(recycleBinService.page(page, size, moduleCode, docType));
    }
}
