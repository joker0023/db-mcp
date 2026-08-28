package com.joker.mcp.config;

import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.zset.Tuple;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Component;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class RedisTools {

    private final RedisConnectionFactory connectionFactory;

    public RedisTools(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @McpTool(description = "List Redis keys matching a pattern using SCAN (non-blocking). " +
        "Pattern supports glob-style wildcards, e.g. 'user:*'. Default '*' matches all keys. " +
        "Redis database index 0-15, default 0.")
    public List<String> listRedisKeys(
            @McpToolParam(description = "Key pattern with wildcards, e.g. 'user:*'. Default '*'") String pattern,
            @McpToolParam(description = "Redis database index (0-15), default 0") Integer dbIndex,
            @McpToolParam(description = "Maximum keys to return, default 50") Integer limit) {
        String p = (pattern == null || pattern.trim().isEmpty()) ? "*" : pattern;
        int max = (limit != null && limit > 0) ? Math.min(limit, 200) : 50;

        List<String> keys = new ArrayList<>();
        try (RedisConnection connection = getConnection(dbIndex)) {
            ScanOptions options = ScanOptions.scanOptions().match(p).count(100).build();
            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext() && keys.size() < max) {
                    keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
                }
            }
        }
        return keys;
    }

    @McpTool(description = "Count Redis keys matching a pattern using SCAN (exact, no result size limit). " +
        "Pattern supports glob-style wildcards, e.g. 'user:*'. Default '*' counts all keys. " +
        "Redis database index 0-15, default 0.")
    public Map<String, Object> countRedisKeys(
            @McpToolParam(description = "Key pattern with wildcards, e.g. 'user:*'. Default '*'") String pattern,
            @McpToolParam(description = "Redis database index (0-15), default 0") Integer dbIndex) {
        String p = (pattern == null || pattern.trim().isEmpty()) ? "*" : pattern;
        long count = 0;
        try (RedisConnection connection = getConnection(dbIndex)) {
            ScanOptions options = ScanOptions.scanOptions().match(p).count(1000).build();
            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext()) {
                    cursor.next();
                    count++;
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("database", (dbIndex != null && dbIndex >= 0) ? dbIndex : 0);
        result.put("pattern", p);
        result.put("count", count);
        return result;
    }

    @McpTool(description = "Get metadata of a Redis key: type, TTL in seconds and size. " +
        "ttlSeconds -1 means no expiration. Redis database index 0-15, default 0.")
    public Map<String, Object> getRedisKeyInfo(
            @McpToolParam(description = "The Redis key") String key,
            @McpToolParam(description = "Redis database index (0-15), default 0") Integer dbIndex) {
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        Map<String, Object> info = new LinkedHashMap<>();
        try (RedisConnection connection = getConnection(dbIndex)) {
            DataType type = connection.keyCommands().type(keyBytes);
            if (type == null || type == DataType.NONE) {
                throw new IllegalArgumentException("Key not found: " + key);
            }
            info.put("key", key);
            info.put("type", type.code());
            info.put("ttlSeconds", connection.keyCommands().ttl(keyBytes));
            if (type == DataType.STRING) {
                info.put("length", connection.stringCommands().strLen(keyBytes));
            } else if (type == DataType.HASH) {
                info.put("fields", connection.hashCommands().hLen(keyBytes));
            } else if (type == DataType.LIST) {
                info.put("items", connection.listCommands().lLen(keyBytes));
            } else if (type == DataType.SET) {
                info.put("members", connection.setCommands().sCard(keyBytes));
            } else if (type == DataType.ZSET) {
                info.put("members", connection.zSetCommands().zCard(keyBytes));
            }
        }
        return info;
    }

    @McpTool(description = "Get the value of a Redis key, automatically detecting the data type: " +
        "string returns text, hash returns field-value map, list returns string array, " +
        "set returns member array, zset returns member-score pairs. " +
        "First 100 elements are returned for collections. Redis database index 0-15, default 0.")
    public Object getRedisValue(
            @McpToolParam(description = "The Redis key") String key,
            @McpToolParam(description = "Redis database index (0-15), default 0") Integer dbIndex) {
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        try (RedisConnection connection = getConnection(dbIndex)) {
            DataType type = connection.keyCommands().type(keyBytes);
            if (type == null || type == DataType.NONE) {
                throw new IllegalArgumentException("Key not found: " + key);
            }
            if (type == DataType.STRING) {
                byte[] value = connection.stringCommands().get(keyBytes);
                return value == null ? null : new String(value, StandardCharsets.UTF_8);
            } else if (type == DataType.HASH) {
                Map<byte[], byte[]> entries = connection.hashCommands().hGetAll(keyBytes);
                Map<String, Object> hash = new LinkedHashMap<>();
                for (Map.Entry<byte[], byte[]> entry : entries.entrySet()) {
                    hash.put(new String(entry.getKey(), StandardCharsets.UTF_8),
                            new String(entry.getValue(), StandardCharsets.UTF_8));
                }
                return hash;
            } else if (type == DataType.LIST) {
                List<byte[]> list = connection.listCommands().lRange(keyBytes, 0, 99);
                List<String> items = new ArrayList<>();
                for (byte[] item : list) {
                    items.add(new String(item, StandardCharsets.UTF_8));
                }
                return items;
            } else if (type == DataType.SET) {
                Set<byte[]> set = connection.setCommands().sMembers(keyBytes);
                List<String> members = new ArrayList<>();
                for (byte[] member : set) {
                    members.add(new String(member, StandardCharsets.UTF_8));
                }
                return members;
            } else if (type == DataType.ZSET) {
                Set<Tuple> tuples = connection.zSetCommands().zRangeWithScores(keyBytes, 0, 99);
                List<Map<String, Object>> scored = new ArrayList<>();
                for (Tuple tuple : tuples) {
                    Map<String, Object> pair = new LinkedHashMap<>();
                    pair.put("member", new String(tuple.getValue(), StandardCharsets.UTF_8));
                    pair.put("score", tuple.getScore());
                    scored.add(pair);
                }
                return scored;
            } else {
                return "Unsupported data type: " + type.code();
            }
        }
    }

    private RedisConnection getConnection(Integer dbIndex) {
        RedisConnection connection = connectionFactory.getConnection();
        int db = (dbIndex != null && dbIndex >= 0) ? dbIndex : 0;
        if (db != 0) {
            connection.select(db);
        }
        return connection;
    }
}
