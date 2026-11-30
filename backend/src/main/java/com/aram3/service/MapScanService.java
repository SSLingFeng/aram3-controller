package com.aram3.service;

import com.aram3.common.BusinessException;
import com.aram3.domain.GameInstance;
import com.aram3.domain.MapCatalog;
import com.aram3.repository.AuditRepository;
import com.aram3.repository.InstanceRepository;
import com.aram3.repository.MapRepository;
import com.aram3.security.AuthFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 实例地图（任务 PBO）自动扫描入库。
 *
 * <p>每个实例有独立的 MPMissions 目录：{@code <游戏服务器目录>/mpmissions/<实例 code>}，
 * 启动时通过 {@code -mpmissions=mpmissions/<code>} 加载（官方要求相对 Arma3 目录）。
 *
 * <p>扫描该目录（递归 3 层，只收 {@code .pbo}）：按绝对路径匹配已入库记录，
 * 大小变化才重算 SHA-256 并更新；新文件新增一行。扫描来源的记录若文件已删除，
 * 只统计为“缺失”，不会自动删库（避免连带删掉其它实例的绑定/历史）。
 */
@Service
public class MapScanService {
    private static final Logger log = LoggerFactory.getLogger(MapScanService.class);

    private static final int MAX_DEPTH = 3;
    private static final String SOURCE_SCAN = "scan";

    private final MapRepository mapRepository;
    private final InstanceRepository instanceRepository;
    private final SettingService settingService;
    private final AuditRepository auditRepository;

    public MapScanService(MapRepository mapRepository,
                          InstanceRepository instanceRepository,
                          SettingService settingService,
                          AuditRepository auditRepository) {
        this.mapRepository = mapRepository;
        this.instanceRepository = instanceRepository;
        this.settingService = settingService;
        this.auditRepository = auditRepository;
    }

    public Map<String, Object> scan(long instanceId) {
        GameInstance inst = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new BusinessException("实例不存在: " + instanceId));
        Path dir = settingService.instanceMpmissionsDir(inst.code());
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new BusinessException("创建实例 MPMissions 目录失败：" + dir + " / " + e.getMessage());
        }

        Map<String, Path> found = new LinkedHashMap<>();
        long totalBytes = 0;
        try (Stream<Path> stream = Files.walk(dir, MAX_DEPTH)) {
            for (Path p : stream.filter(Files::isRegularFile).toList()) {
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".pbo")) {
                    continue;
                }
                Path abs = p.toAbsolutePath().normalize();
                if (found.putIfAbsent(abs.toString(), abs) == null) {
                    try {
                        totalBytes += Files.size(abs);
                    } catch (IOException ignored) {
                        // 文件可能刚好被删除，忽略大小统计
                    }
                }
            }
        } catch (IOException e) {
            throw new BusinessException("扫描实例 MPMissions 目录失败：" + dir + " / " + e.getMessage());
        }

        int added = 0;
        int updated = 0;
        int unchanged = 0;
        for (Path abs : found.values()) {
            String fileName = abs.getFileName().toString();
            String mapKey = fileName.replaceAll("(?i)\\.pbo$", "");
            long size;
            try {
                size = Files.size(abs);
            } catch (IOException e) {
                continue;
            }
            Optional<MapCatalog> existing = mapRepository.findByPath(abs.toString());
            if (existing.isEmpty()) {
                mapRepository.create(new MapCatalog(
                        null, mapKey, mapKey, fileName, abs.toString(), size,
                        sha256(abs), SOURCE_SCAN, inst.id(), null, null, null));
                added++;
            } else {
                MapCatalog cur = existing.get();
                boolean sizeChanged = cur.fileSize() == null || cur.fileSize() != size;
                boolean ownerChanged = cur.instanceId() == null || cur.instanceId() != inst.id();
                if (sizeChanged || ownerChanged) {
                    mapRepository.updateScanned(cur.id(), inst.id(), fileName, mapKey, size,
                            sizeChanged ? sha256(abs) : cur.checksum());
                    updated++;
                } else {
                    unchanged++;
                }
            }
        }

        List<String> missing = new ArrayList<>();
        for (MapCatalog m : mapRepository.findByInstance(inst.id())) {
            if (!SOURCE_SCAN.equals(m.sourceType())) {
                continue;
            }
            if (m.filePath() == null || !Files.isRegularFile(Path.of(m.filePath()))) {
                missing.add(m.fileName() == null ? String.valueOf(m.id()) : m.fileName());
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instanceId", inst.id());
        result.put("instanceCode", inst.code());
        result.put("scanDir", dir.toString());
        result.put("found", found.size());
        result.put("added", added);
        result.put("updated", updated);
        result.put("unchanged", unchanged);
        result.put("missing", missing.size());
        result.put("missingItems", missing);
        result.put("totalBytes", totalBytes);
        auditRepository.log(AuthFacade.currentUserId(), "map.scan", "instance", inst.id(),
                "found=" + found.size() + ",added=" + added + ",updated=" + updated
                        + ",unchanged=" + unchanged + ",missing=" + missing.size(), null);
        log.info("实例 {} 地图扫描完成：{}，发现 {}，新增 {}，更新 {}，未变化 {}，缺失 {}",
                inst.code(), dir, found.size(), added, updated, unchanged, missing.size());
        return result;
    }

    private static String sha256(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("计算地图 SHA-256 失败: {} / {}", file, e.getMessage());
            return null;
        }
    }
}
