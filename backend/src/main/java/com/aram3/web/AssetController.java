package com.aram3.web;

import com.aram3.common.ApiResponse;
import com.aram3.domain.InstanceMod;
import com.aram3.domain.MapCatalog;
import com.aram3.domain.ModCatalog;
import com.aram3.repository.ModRepository;
import com.aram3.service.AssetService;
import com.aram3.service.InstanceService;
import com.aram3.service.MapScanService;
import com.aram3.service.ModImportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AssetController {
    private final AssetService assetService;
    private final ModRepository modRepository;
    private final ModImportService modImportService;
    private final InstanceService instanceService;
    private final MapScanService mapScanService;

    public AssetController(AssetService assetService, ModRepository modRepository,
                           ModImportService modImportService, InstanceService instanceService,
                           MapScanService mapScanService) {
        this.assetService = assetService;
        this.modRepository = modRepository;
        this.modImportService = modImportService;
        this.instanceService = instanceService;
        this.mapScanService = mapScanService;
    }

    // ==================== 地图（全局目录，写操作需 map:manage） ====================

    @GetMapping("/maps")
    public ApiResponse<List<MapCatalog>> maps(@RequestParam(required = false) Long instanceId) {
        return ApiResponse.ok(assetService.listMaps(instanceId));
    }

    @PostMapping("/maps")
    @PreAuthorize("hasAuthority('map:manage')")
    public ApiResponse<MapCatalog> uploadMap(
            @RequestParam long instanceId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String mapKey,
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(assetService.uploadMap(instanceId, name, mapKey, file));
    }

    @DeleteMapping("/maps/{id}")
    @PreAuthorize("hasAuthority('map:manage')")
    public ApiResponse<Void> deleteMap(@PathVariable long id) {
        assetService.deleteMap(id);
        return ApiResponse.ok();
    }

    /** 扫描该实例自己的 MPMissions 目录，把 .pbo 自动登记到地图库。 */
    @PostMapping("/maps/actions/scan")
    @PreAuthorize("hasAuthority('map:manage')")
    public ApiResponse<Map<String, Object>> scanMaps(@RequestParam long instanceId) {
        return ApiResponse.ok(mapScanService.scan(instanceId));
    }

    // ==================== 实例地图绑定（实例级 can_manage_map） ====================

    @PostMapping("/instances/{instanceId}/maps/{mapId}")
    public ApiResponse<MapCatalog> bindMap(
            @PathVariable long instanceId,
            @PathVariable long mapId,
            @RequestParam(defaultValue = "false") boolean active) {
        instanceService.requireManageMap(instanceId);
        return ApiResponse.ok(assetService.bindMap(instanceId, mapId, active));
    }

    // ==================== 模组库（全局，写操作需 mod:manage） ====================

    @GetMapping("/mods")
    public ApiResponse<List<Map<String, Object>>> mods() {
        return ApiResponse.ok(assetService.listMods());
    }

    @PostMapping("/mods")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<ModCatalog> createMod(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(assetService.createMod(
                body.get("name"), body.get("workshopId"), body.get("loadType")));
    }

    @PostMapping(value = "/mods/preset-import", consumes = "multipart/form-data")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> importHtml(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(modImportService.importHtml(file));
    }

    @PostMapping("/mods/{id}/actions/download")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> downloadMod(@PathVariable long id,
                                                       @RequestBody(required = false) Map<String, String> body) {
        String mode = body == null ? "DIRECT" : body.getOrDefault("mode", "DIRECT");
        return ApiResponse.ok(assetService.downloadMod(id, mode));
    }

    public record UpdateModsRequest(List<Long> modIds, Boolean all, String mode) {}

    @PostMapping("/mods/actions/update")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> updateMods(@RequestBody UpdateModsRequest req) {
        boolean all = Boolean.TRUE.equals(req.all());
        return ApiResponse.ok(assetService.updateMods(req.modIds(), all, req.mode()));
    }

    @PostMapping("/mods/actions/local-search")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Map<String, Object>> localSearch() {
        return ApiResponse.ok(assetService.localSearch());
    }

    // ==================== 实例模组加载配置（实例级 can_manage_mod） ====================

    public record InstanceModItem(Long modId, String loadType) {}

    public record SaveInstanceModsRequest(List<InstanceModItem> items) {}

    @PutMapping("/instances/{instanceId}/mods/load-list")
    public ApiResponse<List<InstanceMod>> saveLoadList(
            @PathVariable long instanceId,
            @RequestBody SaveInstanceModsRequest req) {
        instanceService.requireManageMod(instanceId);
        java.util.Map<Long, String> desired = new java.util.HashMap<>();
        if (req.items() != null) {
            for (InstanceModItem item : req.items()) {
                if (item.modId() == null) {
                    continue;
                }
                String loadType = item.loadType();
                if ("BOTH".equals(loadType) || "SERVER_ONLY".equals(loadType)) {
                    desired.put(item.modId(), loadType);
                }
            }
        }
        // remove unbound
        for (InstanceMod existing : modRepository.findInstanceMods(instanceId)) {
            if (!desired.containsKey(existing.modId())) {
                assetService.unbindMod(instanceId, existing.modId());
            }
        }
        // upsert desired
        int order = 0;
        for (Map.Entry<Long, String> e : desired.entrySet()) {
            assetService.bindMod(instanceId, e.getKey(), e.getValue(), 1, order++);
        }
        return ApiResponse.ok(modRepository.findInstanceMods(instanceId));
    }

    /** 实例内导入 HTML 模组预设：缺失模组自动加入模组库，返回解析结果供前端勾选。 */
    @PostMapping(value = "/instances/{instanceId}/mods/preset-import", consumes = "multipart/form-data")
    public ApiResponse<Map<String, Object>> importInstancePreset(
            @PathVariable long instanceId,
            @RequestParam("file") MultipartFile file) {
        instanceService.requireManageMod(instanceId);
        return ApiResponse.ok(modImportService.importHtml(file));
    }

    /** 校验实例已启用模组的本地目录是否完整（启动前也会强制校验）。 */
    @GetMapping("/instances/{instanceId}/mods/check")
    public ApiResponse<Map<String, Object>> checkInstanceMods(@PathVariable long instanceId) {
        instanceService.requireManageMod(instanceId);
        List<Map<String, Object>> missing = instanceService.missingMods(instanceId);
        return ApiResponse.ok(Map.of("ready", missing.isEmpty(), "missing", missing));
    }

    @PostMapping("/instances/{instanceId}/mods")
    public ApiResponse<Void> bindMod(
            @PathVariable long instanceId,
            @RequestBody Map<String, Object> body) {
        instanceService.requireManageMod(instanceId);
        long modId = Long.parseLong(String.valueOf(body.get("modId")));
        String loadType = String.valueOf(body.getOrDefault("loadType", "BOTH"));
        int enabled = Integer.parseInt(String.valueOf(body.getOrDefault("enabled", 1)));
        int loadOrder = Integer.parseInt(String.valueOf(body.getOrDefault("loadOrder", 0)));
        assetService.bindMod(instanceId, modId, loadType, enabled, loadOrder);
        return ApiResponse.ok();
    }

    @DeleteMapping("/instances/{instanceId}/mods/{modId}")
    public ApiResponse<Void> unbindMod(@PathVariable long instanceId, @PathVariable long modId) {
        instanceService.requireManageMod(instanceId);
        assetService.unbindMod(instanceId, modId);
        return ApiResponse.ok();
    }

    @DeleteMapping("/mods/{id}")
    @PreAuthorize("hasAuthority('mod:manage')")
    public ApiResponse<Void> deleteMod(@PathVariable long id) {
        assetService.deleteMod(id);
        return ApiResponse.ok();
    }

    @GetMapping("/instances/{instanceId}/mods")
    public ApiResponse<List<InstanceMod>> instanceMods(@PathVariable long instanceId) {
        instanceService.requireManageMod(instanceId);
        return ApiResponse.ok(modRepository.findInstanceMods(instanceId));
    }
}
