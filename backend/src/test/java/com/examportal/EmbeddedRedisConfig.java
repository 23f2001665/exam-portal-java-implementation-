package com.examportal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;

import org.springframework.boot.autoconfigure.data.redis.RedisConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import redis.embedded.RedisServer;

/**
 * Runs a real Redis server from a binary bundled in a test dependency, so tests and the local dev
 * runner need neither Docker nor an installed Redis. One server on a free port is shared by every
 * Spring context in the JVM and stopped when the JVM exits.
 */
@TestConfiguration(proxyBeanMethods = false)
public class EmbeddedRedisConfig {

    private static final String HOST = "127.0.0.1";

    private static int port;

    private static synchronized int port() {
        if (port == 0) {
            try {
                int freePort = freePort();
                RedisServer server = RedisServer.newRedisServer()
                        .bind(HOST)
                        .port(freePort)
                        // Nothing here needs to outlive the process: never write a snapshot to disk.
                        .setting("save \"\"")
                        .setting("appendonly no")
                        .build();
                server.start();
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        server.stop();
                    } catch (IOException ignored) {
                        // The process is exiting anyway.
                    }
                }));
                port = freePort;
            } catch (IOException ex) {
                throw new UncheckedIOException("Could not start embedded Redis", ex);
            }
        }
        return port;
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName(HOST))) {
            return socket.getLocalPort();
        }
    }

    @Bean
    RedisConnectionDetails redisConnectionDetails() {
        int redisPort = port();
        return new RedisConnectionDetails() {
            @Override
            public Standalone getStandalone() {
                return Standalone.of(HOST, redisPort);
            }
        };
    }
}
