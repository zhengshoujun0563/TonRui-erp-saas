package com.shengyitong.erp.document.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.document.entity.DocRecycleIndex;
import com.shengyitong.erp.document.service.RecycleBinService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/recycle-bin")
public class RecycleBinController {

    private final RecycleBinService recycleBinService;

    public RecycleBinController(RecycleBinService recycleBinService) {
        this.recycleBinService = recycleBinService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('doc:recycle:manage')")
    public ApiResponse<List<DocRecycleIndex>> list() {
        return ApiResponse.ok(recycleBinService.listInBin());
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAuthority('doc:recycle:manage')")
    public ApiResponse<Map<String, Object>> restore(@PathVariable Long id) {
        return ApiResponse.ok(recycleBinService.restore(id));
    }

    @DeleteMapping("/{id}/purge")
    @PreAuthorize("hasAuthority('doc:recycle:manage')")
    public ApiResponse<Map<String, Object>> purge(@PathVariable Long id) {
        return ApiResponse.ok(recycleBinService.purge(id));
    }
}
