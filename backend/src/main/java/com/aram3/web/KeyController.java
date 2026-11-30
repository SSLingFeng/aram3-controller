package com.aram3.web;

import com.aram3.common.ApiResponse;
import com.aram3.service.KeyService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class KeyController {
    private final KeyService keyService;

    public KeyController(KeyService keyService) {
        this.keyService = keyService;
    }

    public record MoveKeysRequest(Boolean all, List<Long> modIds, String mode) {}
    public record DeleteKeysRequest(List<String> fileNames) {}

    @GetMapping("/keys")
    public ApiResponse<List<Map<String, Object>>> listKeys() {
        return ApiResponse.ok(keyService.listKeys());
    }

    @PostMapping("/mods/actions/move-keys")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> moveKeys(@RequestBody(required = false) MoveKeysRequest req) {
        boolean all = req == null || !Boolean.FALSE.equals(req.all());
        List<Long> ids = req == null ? null : req.modIds();
        String mode = req == null ? null : req.mode();
        return ApiResponse.ok(keyService.moveKeys(all, ids, mode));
    }

    @DeleteMapping("/keys")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Void> deleteKey(@RequestParam String fileName) {
        keyService.deleteKey(fileName);
        return ApiResponse.ok();
    }

    @PostMapping("/keys/batch-delete")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> batchDeleteKeys(@RequestBody DeleteKeysRequest req) {
        return ApiResponse.ok(keyService.deleteKeys(req == null ? null : req.fileNames()));
    }

    @PostMapping("/keys/upload")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(keyService.uploadKey(file));
    }
}
