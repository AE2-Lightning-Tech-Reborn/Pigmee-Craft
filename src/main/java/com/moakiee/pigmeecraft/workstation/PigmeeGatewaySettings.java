package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.config.PigmeeClientConfig;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Resolves loopback HTTP/SSE/MCP gateway settings from config files with JVM property
 * and environment-variable overrides for automation and tests.
 */
public final class PigmeeGatewaySettings {
    public static final String SERVER_ENABLE_PROP = "pigmeecraft.pigmeeServerHttp";
    public static final String SERVER_PORT_PROP = "pigmeecraft.pigmeeServerHttpPort";
    public static final String SERVER_CREDENTIALS_ENV = "PIGMEE_HTTP_CREDENTIALS";
    public static final String CLIENT_ENABLE_PROP = "pigmeecraft.pigmeeClientHttp";
    public static final String CLIENT_PORT_PROP = "pigmeecraft.pigmeeClientHttpPort";
    public static final String CLIENT_TOKEN_ENV = "PIGMEE_CLIENT_HTTP_TOKEN";
    private static final long MAX_TOKEN_FILE_BYTES = 4_096;

    private PigmeeGatewaySettings() {}

    public record ServerConfig(boolean enabled, int port, Path credentialsPath) {}

    public record ClientConfig(boolean enabled, int port, String envToken, Path tokenPath) {}

    public static ServerConfig server() {
        return resolveServer(
                System.getProperty(SERVER_ENABLE_PROP),
                System.getProperty(SERVER_PORT_PROP),
                System.getenv(SERVER_CREDENTIALS_ENV),
                PigmeeCommonConfig.serverHttpEnabled(),
                PigmeeCommonConfig.serverHttpPort(),
                PigmeeCommonConfig.serverHttpCredentialsFile(),
                configDir());
    }

    public static ClientConfig client() {
        return resolveClient(
                System.getProperty(CLIENT_ENABLE_PROP),
                System.getProperty(CLIENT_PORT_PROP),
                System.getenv(CLIENT_TOKEN_ENV),
                PigmeeClientConfig.clientHttpEnabled(),
                PigmeeClientConfig.clientHttpPort(),
                PigmeeClientConfig.clientHttpTokenFile(),
                configDir());
    }

    static ServerConfig resolveServer(
            String enableProp,
            String portProp,
            String credentialsEnv,
            boolean configEnabled,
            int configPort,
            String configCredentialsFile,
            Path baseConfigDir) {
        boolean enabled = enableProp != null ? Boolean.parseBoolean(enableProp) : configEnabled;
        int port = resolvePort(portProp, configPort);
        Path credentialsPath = resolvePath(credentialsEnv, configCredentialsFile, baseConfigDir);
        return new ServerConfig(enabled, port, credentialsPath);
    }

    static ClientConfig resolveClient(
            String enableProp,
            String portProp,
            String tokenEnv,
            boolean configEnabled,
            int configPort,
            String configTokenFile,
            Path baseConfigDir) {
        boolean enabled = enableProp != null ? Boolean.parseBoolean(enableProp) : configEnabled;
        int port = resolvePort(portProp, configPort);
        String env = tokenEnv != null && !tokenEnv.isBlank() ? tokenEnv.trim() : null;
        Path tokenPath = resolvePath(null, configTokenFile, baseConfigDir);
        return new ClientConfig(enabled, port, env, tokenPath);
    }

    public static String loadClientToken(ClientConfig config) throws IOException {
        if (config.envToken() != null) {
            return validateToken(config.envToken());
        }
        if (config.tokenPath() == null || !Files.isRegularFile(config.tokenPath())) {
            return null;
        }
        if (Files.size(config.tokenPath()) > MAX_TOKEN_FILE_BYTES) {
            throw new IllegalArgumentException("Client token file exceeds size limit");
        }
        for (String line : Files.readAllLines(config.tokenPath(), StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                return validateToken(trimmed);
            }
        }
        throw new IllegalArgumentException("Client token file is empty");
    }

    static String validateToken(String token) {
        if (token == null || token.length() < 32 || token.length() > 256) {
            throw new IllegalArgumentException("HTTP token must be 32-256 characters");
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                throw new IllegalArgumentException("HTTP token must not contain whitespace or control characters");
            }
        }
        return token;
    }

    private static int resolvePort(String prop, int fallback) {
        if (prop == null || prop.isBlank()) {
            return fallback;
        }
        return Integer.parseInt(prop.trim());
    }

    private static Path resolvePath(String envOverride, String configValue, Path baseConfigDir) {
        if (envOverride != null && !envOverride.isBlank()) {
            return Path.of(envOverride.trim());
        }
        if (configValue == null || configValue.isBlank()) {
            return null;
        }
        Path candidate = Path.of(configValue.trim());
        return candidate.isAbsolute() || baseConfigDir == null
                ? candidate
                : baseConfigDir.resolve(candidate);
    }

    private static Path configDir() {
        try {
            return FMLPaths.CONFIGDIR.get();
        } catch (Throwable ignored) {
            return Path.of("config");
        }
    }
}
