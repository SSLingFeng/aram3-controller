package com.aram3.service;

import com.aram3.common.BusinessException;
import com.aram3.domain.GameInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 把实例的 RCON 配置同步到 BattlEye 自己的配置文件。
 *
 * <p>依据 Bohemia 官方 wiki（BattlEye → RCon）：RCON 由 BattlEye 提供，配置文件为
 * {@code beserver_x64.cfg}（64 位服务端）/ {@code beserver.cfg}（32 位），
 * 放在 BattlEye 工作目录；使用 {@code -profiles} 启动时该目录为
 * {@code <profiles>/BattlEye}，即 {@code <实例根目录>/profiles/BattlEye/}。
 *
 * <p>官方约束：{@code RConPort} 不能落在游戏端口的保留区间（gamePort +0 ~ +4，
 * 默认即 2302-2306），否则 BattlEye 无法绑定该端口；{@code RConIP} 省略时等价于 0.0.0.0。
 *
 * <p>BE 加载后会把配置文件重命名为 {@code BEServer_x64_active_<id>.cfg}，
 * 所以每次启动前都必须清理旧文件并重新生成，否则下一次启动就没有 RCON 配置。
 */
@Service
public class BattlEyeConfigService {
    private static final Logger log = LoggerFactory.getLogger(BattlEyeConfigService.class);

    private static final String PROFILE_DIR = "profiles";
    private static final String BE_DIR = "BattlEye";
    private static final String CONFIG_FILE = "beserver_x64.cfg";

    /** 游戏端口之后的保留端口数（gamePort +0 ~ +4，Steam/查询等）。 */
    private static final int RESERVED_PORT_RANGE = 4;

    /** 本服务管理的 BE 配置文件：beserver.cfg / beserver_x64.cfg / *_active_<id>.cfg。 */
    private static final Pattern MANAGED_FILE =
            Pattern.compile("(?i)^beserver(_x64)?(_active_[0-9a-z]+)?\\.cfg$");

    /** BE 配置文件路径：&lt;实例根目录&gt;/profiles/BattlEye/beserver_x64.cfg。 */
    public Path configPath(GameInstance inst) {
        return configDir(inst).resolve(CONFIG_FILE).toAbsolutePath().normalize();
    }

    public Path configDir(GameInstance inst) {
        return Path.of(inst.rootPath()).resolve(PROFILE_DIR).resolve(BE_DIR).toAbsolutePath().normalize();
    }

    /**
     * 按实例当前的 RCON 端口/密码重写 BE 配置；未配置端口/密码时仅清理旧文件（相当于关闭 RCON）。
     *
     * @throws BusinessException 端口落在游戏端口保留区间、密码含空白字符，或目录/文件写入失败
     */
    public void sync(GameInstance inst) {
        Integer port = inst.rconPort();
        String password = inst.rconPassword();
        if (port != null && port > 0) {
            requirePortOutsideReservedRange(inst, port);
        }

        Path dir = configDir(inst);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new BusinessException("创建 BattlEye 配置目录失败：" + dir + " / " + e.getMessage());
        }
        removeStale(dir);

        if (port == null || port <= 0 || password == null || password.isBlank()) {
            log.info("实例 {} 未配置 RCON 端口/密码，跳过 BattlEye 配置", inst.code());
            return;
        }
        String pwd = password.trim();
        if (pwd.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("RCON 密码不能包含空格/制表符（BattlEye 配置为空格分隔）");
        }

        // RConIP 官方说明：省略等价于 0.0.0.0（监听所有 IPv4），这里显式写出便于排查
        String content = "RConPassword " + pwd + "\r\n"
                + "RConPort " + port + "\r\n"
                + "RConIP 0.0.0.0\r\n";
        Path file = configPath(inst);
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new BusinessException("写入 BattlEye 配置失败：" + file + " / " + e.getMessage());
        }
        log.info("实例 {} 的 BattlEye RCON 配置已同步：{} (RConPort={})", inst.code(), file, port);
    }

    /** 官方规则：RConPort 不能占用 gamePort +0 ~ +4 的保留端口。 */
    private static void requirePortOutsideReservedRange(GameInstance inst, int port) {
        Integer gamePort = inst.gamePort();
        if (gamePort == null || gamePort <= 0) {
            return;
        }
        int maxReserved = gamePort + RESERVED_PORT_RANGE;
        if (port >= gamePort && port <= maxReserved) {
            throw new BusinessException("RCON 端口 " + port + " 落在游戏端口 " + gamePort
                    + " 的保留区间（" + gamePort + "-" + maxReserved
                    + "，BattlEye 不允许使用），请改用例如 " + (maxReserved + 1) + " 或其它未占用端口");
        }
    }

    /** 清理 BE 启动后产生的旧文件（被 BE 占用时忽略，下次启动前还会再清理）。 */
    private void removeStale(Path dir) {
        try (var stream = Files.list(dir)) {
            List<Path> stale = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> MANAGED_FILE.matcher(p.getFileName().toString()).matches())
                    .toList();
            for (Path p : stale) {
                try {
                    if (Files.deleteIfExists(p)) {
                        log.debug("已清理旧的 BattlEye 配置：{}", p);
                    }
                } catch (IOException e) {
                    log.warn("清理旧 BattlEye 配置失败（可能正被占用）：{} / {}", p, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("列出 BattlEye 配置目录失败：{} / {}", dir, e.getMessage());
        }
    }
}
