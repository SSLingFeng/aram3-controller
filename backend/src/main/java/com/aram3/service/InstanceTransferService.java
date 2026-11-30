package com.aram3.service;

import com.aram3.common.BusinessException;
import com.aram3.domain.GameInstance;
import com.aram3.domain.InstanceMod;
import com.aram3.domain.ModCatalog;
import com.aram3.repository.AuditRepository;
import com.aram3.repository.InstanceRepository;
import com.aram3.repository.ModRepository;
import com.aram3.security.AuthFacade;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * 实例导入 / 导出。
 *
 * <p>压缩包结构（仅兼容本系统自身导出的格式）：
 * <pre>
 *   instance.json          实例配置 + 模组加载列表
 *   instance-files/...     data/instances/&lt;code&gt; 目录下的全部内容
 * </pre>
 */
@Service
public class InstanceTransferService {
    private static final String FORMAT = "aram3-instance-export";
    private static final int VERSION = 1;
    private static final String MANIFEST = "instance.json";
    private static final String FILE_ROOT = "instance-files";
    private static final String CODE_PATTERN = "[a-zA-Z0-9_-]{1,64}";
    private static final int MAX_ENTRIES = 100_000;

    private final InstanceService instanceService;
    private final InstanceRepository instanceRepository;
    private final ModRepository modRepository;
    private final AuditRepository auditRepository;
    private final SettingService settingService;
    private final ObjectMapper objectMapper;

    public InstanceTransferService(InstanceService instanceService,
                                   InstanceRepository instanceRepository,
                                   ModRepository modRepository,
                                   AuditRepository auditRepository,
                                   SettingService settingService,
                                   ObjectMapper objectMapper) {
        this.instanceService = instanceService;
        this.instanceRepository = instanceRepository;
        this.modRepository = modRepository;
        this.auditRepository = auditRepository;
        this.settingService = settingService;
        this.objectMapper = objectMapper;
    }

    // ---------------------------------------------------------------- export

    public void exportInstance(long id, OutputStream outputStream) {
        GameInstance instance = instanceService.get(id);
        auditRepository.log(AuthFacade.currentUserId(), "instance.export", "instance", id, instance.code(), null);
        Path base = Path.of(settingService.instancesDir()).toAbsolutePath().normalize();
        Path root = Path.of(instance.rootPath()).toAbsolutePath().normalize();

        if (!Files.isDirectory(root)) {
            throw new BusinessException("实例目录不存在: " + root);
        }
        try {
            // 解析真实路径，防止通过符号链接导出实例根目录之外的文件
            Path realRoot = root.toRealPath();
            Path realBase = base.toRealPath();
            if (!realRoot.startsWith(realBase)) {
                throw new BusinessException("实例目录不在实例根目录下，拒绝导出: " + root);
            }
            root = realRoot;
        } catch (IOException e) {
            throw new BusinessException("读取实例目录失败: " + e.getMessage());
        }

        Map<String, Object> manifest = buildManifest(instance);
        try (ZipOutputStream zip = new ZipOutputStream(outputStream, StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));
            zip.closeEntry();

            try (Stream<Path> walk = Files.walk(root)) {
                for (Path path : walk.sorted().toList()) {
                    if (path.equals(root) || Files.isSymbolicLink(path)) {
                        continue;
                    }
                    String relative = root.relativize(path).toString().replace('\\', '/');
                    if (relative.isBlank()) {
                        continue;
                    }
                    String entryName = FILE_ROOT + "/" + relative;
                    if (Files.isDirectory(path)) {
                        if (!entryName.endsWith("/")) {
                            entryName += "/";
                        }
                        zip.putNextEntry(new ZipEntry(entryName));
                        zip.closeEntry();
                    } else if (Files.isRegularFile(path)) {
                        zip.putNextEntry(new ZipEntry(entryName));
                        Files.copy(path, zip);
                        zip.closeEntry();
                    }
                }
            }
        } catch (IOException e) {
            throw new BusinessException("导出实例失败: " + e.getMessage());
        }
    }

    private Map<String, Object> buildManifest(GameInstance instance) {
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("format", FORMAT);
        manifest.put("version", VERSION);
        manifest.put("exportedAt", Instant.now().toString());
        manifest.put("fileRoot", FILE_ROOT);

        Map<String, Object> im = new LinkedHashMap<>();
        im.put("code", instance.code());
        im.put("name", instance.name());
        im.put("description", instance.description());
        im.put("gamePort", instance.gamePort());
        im.put("steamQueryPort", instance.steamQueryPort());
        im.put("bindIp", instance.bindIp());
        im.put("rconHost", instance.rconHost());
        im.put("rconPort", instance.rconPort());
        im.put("rconPassword", instance.rconPassword());
        im.put("maxPlayers", instance.maxPlayers());
        im.put("profileName", instance.profileName());
        im.put("startScript", instance.startScript());
        im.put("extraArgs", instance.extraArgs());
        im.put("enabled", instance.enabled());
        manifest.put("instance", im);

        List<Map<String, Object>> mods = new ArrayList<>();
        for (InstanceMod link : modRepository.findInstanceMods(instance.id())) {
            ModCatalog mod = modRepository.findModById(link.modId()).orElse(null);
            if (mod == null) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("workshopId", mod.workshopId());
            m.put("name", mod.name());
            m.put("author", mod.author());
            m.put("version", mod.version());
            m.put("defaultLoadType", mod.defaultLoadType());
            m.put("description", mod.description());
            m.put("loadType", link.loadType());
            m.put("enabled", link.enabled());
            m.put("loadOrder", link.loadOrder());
            m.put("customArgs", link.customArgs());
            mods.add(m);
        }
        manifest.put("mods", mods);
        return manifest;
    }

    // ---------------------------------------------------------------- import

    @Transactional
    public Map<String, Object> importInstance(MultipartFile file, Long userId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择实例压缩包");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase().endsWith(".zip")) {
            throw new BusinessException("仅支持本系统导出的 .zip 实例压缩包");
        }

        Path tempZip = null;
        Path base = Path.of(settingService.instancesDir()).toAbsolutePath().normalize();
        Path finalRoot = null;
        try {
            Files.createDirectories(base);
            tempZip = Files.createTempFile("aram3-instance-import-", ".zip");
            file.transferTo(tempZip);

            try (ZipFile zip = new ZipFile(tempZip.toFile(), StandardCharsets.UTF_8)) {
                JsonNode manifest = readManifest(zip);
                GameInstance draft = readDraft(manifest, userId);

                if (instanceRepository.findByCode(draft.code()).isPresent()) {
                    throw new BusinessException("实例 code 已存在: " + draft.code());
                }
                Path target = base.resolve(draft.code()).normalize();
                if (!target.startsWith(base)) {
                    throw new BusinessException("实例 code 非法");
                }
                if (Files.exists(target)) {
                    throw new BusinessException("实例目录已存在，拒绝覆盖: " + target);
                }
                // 端口冲突检查（与新建实例一致）
                instanceService.checkPortConflict(draft);

                finalRoot = target;
                Files.createDirectories(finalRoot);
                int fileCount = extractFiles(zip, finalRoot);

                GameInstance created = instanceService.create(draft, userId);
                int modCount = bindMods(created.id(), manifest.path("mods"), userId);
                auditRepository.log(userId, "instance.import", "instance", created.id(), created.code(), null);

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("id", created.id());
                result.put("code", created.code());
                result.put("name", created.name());
                result.put("modCount", modCount);
                result.put("fileCount", fileCount);
                return result;
            }
        } catch (BusinessException e) {
            deleteQuietly(finalRoot);
            throw e;
        } catch (Exception e) {
            deleteQuietly(finalRoot);
            throw new BusinessException("导入实例失败: " + e.getMessage());
        } finally {
            if (tempZip != null) {
                try {
                    Files.deleteIfExists(tempZip);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private JsonNode readManifest(ZipFile zip) throws IOException {
        ZipEntry entry = zip.getEntry(MANIFEST);
        if (entry == null) {
            throw new BusinessException("压缩包缺少 " + MANIFEST);
        }
        try (InputStream in = zip.getInputStream(entry)) {
            JsonNode root = objectMapper.readTree(in);
            if (root == null || !FORMAT.equals(root.path("format").asText())) {
                throw new BusinessException("不是本系统导出的实例压缩包");
            }
            if (root.path("version").asInt(-1) != VERSION) {
                throw new BusinessException("不支持的实例压缩包版本");
            }
            return root;
        }
    }

    private GameInstance readDraft(JsonNode manifest, Long userId) {
        JsonNode im = manifest.path("instance");
        if (!im.isObject()) {
            throw new BusinessException("instance.json 缺少 instance 配置");
        }
        String code = text(im, "code");
        if (code == null || !code.matches(CODE_PATTERN)) {
            throw new BusinessException("实例 code 非法");
        }
        String name = text(im, "name");
        if (name == null || name.isBlank()) {
            throw new BusinessException("实例名称不能为空");
        }
        Integer gamePort = intOrNull(im, "gamePort");
        Integer steamQueryPort = intOrNull(im, "steamQueryPort");
        Integer rconPort = intOrNull(im, "rconPort");
        Integer maxPlayers = intOrNull(im, "maxPlayers");
        validatePort("gamePort", gamePort);
        validatePort("steamQueryPort", steamQueryPort);
        validatePort("rconPort", rconPort);
        if (maxPlayers != null && maxPlayers < 1) {
            throw new BusinessException("maxPlayers 必须大于 0");
        }
        int enabled = im.path("enabled").asInt(1) == 1 ? 1 : 0;
        return new GameInstance(
                null,
                code,
                name,
                text(im, "description"),
                null,
                gamePort,
                steamQueryPort,
                text(im, "bindIp"),
                text(im, "rconHost"),
                rconPort,
                text(im, "rconPassword"),
                maxPlayers,
                text(im, "profileName"),
                text(im, "startScript"),
                text(im, "extraArgs"),
                "STOPPED",
                enabled,
                userId,
                null,
                null
        );
    }

    private int extractFiles(ZipFile zip, Path root) throws IOException {
        int count = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            String name = entry.getName().replace('\\', '/');
            if (!name.startsWith(FILE_ROOT + "/")) {
                continue;
            }
            String relative = name.substring(FILE_ROOT.length() + 1);
            if (relative.isBlank()) {
                continue;
            }
            Path target = root.resolve(relative).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("压缩包包含非法路径: " + name);
            }
            if (entry.isDirectory()) {
                Files.createDirectories(target);
            } else {
                Files.createDirectories(target.getParent());
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
                count++;
                if (count > MAX_ENTRIES) {
                    throw new BusinessException("压缩包文件数量过多");
                }
            }
        }
        return count;
    }

    private int bindMods(long instanceId, JsonNode modsNode, Long userId) {
        if (modsNode == null || !modsNode.isArray()) {
            return 0;
        }
        int count = 0;
        for (JsonNode m : modsNode) {
            String workshopId = text(m, "workshopId");
            if (workshopId == null || !workshopId.matches("\\d{5,12}")) {
                throw new BusinessException("模组数据无效: workshopId=" + workshopId);
            }
            ModCatalog mod = modRepository.findModByWorkshopId(workshopId).orElse(null);
            if (mod == null) {
                String name = textOr(m, "name", "Workshop " + workshopId);
                String defaultLoadType = textOr(m, "defaultLoadType", "BOTH");
                long id = modRepository.createMod(new ModCatalog(
                        null,
                        name,
                        workshopId,
                        text(m, "author"),
                        text(m, "version"),
                        null, null, null, null,
                        defaultLoadType,
                        "PENDING",
                        text(m, "description"),
                        userId,
                        null, null
                ));
                mod = modRepository.findModById(id).orElseThrow();
            }
            String loadType = textOr(m, "loadType", "BOTH");
            if (!"BOTH".equals(loadType) && !"SERVER_ONLY".equals(loadType)) {
                loadType = "BOTH";
            }
            int enabled = m.path("enabled").asInt(1) == 1 ? 1 : 0;
            int loadOrder = m.path("loadOrder").asInt(0);
            modRepository.bindInstanceMod(instanceId, mod.id(), loadType, enabled, loadOrder, text(m, "customArgs"));
            count++;
        }
        return count;
    }

    // ---------------------------------------------------------------- helpers

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String textOr(JsonNode node, String field, String defaultValue) {
        String value = text(node, field);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static Integer intOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isNumber()) {
            throw new BusinessException("字段 " + field + " 必须是数字");
        }
        return value.asInt();
    }

    private static void validatePort(String field, Integer port) {
        if (port != null && (port < 1 || port > 65535)) {
            throw new BusinessException("字段 " + field + " 端口范围必须是 1-65535");
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
