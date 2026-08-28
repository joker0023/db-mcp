package com.joker.mcp.config;

import org.springframework.stereotype.Component;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class DatabaseTools {

    private final JdbcTemplate jdbcTemplate;

    // 仅允许字母、数字、下划线，防止 SQL 注入
    private static final Pattern DB_NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]+$");

    public DatabaseTools(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @McpTool(description = "List all database names in the MySQL server.")
    public List<String> listAllDatabases() {
        return jdbcTemplate.queryForList("SHOW DATABASES", String.class);
    }

    @McpTool(description = "List all table names in the specified database. Use 'SHOW DATABASES' to find available databases first.")
    public List<String> listAllTables(@McpToolParam(description = "The database name to list tables from") String database) {
        validateDbName(database);
        return jdbcTemplate.queryForList(
            "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = ?",
            String.class, database);
    }

    @McpTool(description = "Execute a SELECT SQL query on the MySQL server and return the results. " +
        "Use database.table syntax to query any database, e.g. SELECT * FROM pms_mice_db.mice_order LIMIT 10")
    public List<Map<String, Object>> queryDatabase(
            @McpToolParam(description = "The SELECT SQL query to execute. Use db.table syntax for cross-database queries.") String sql) {
        String trimmed = sql.trim().toLowerCase();
        if (!trimmed.startsWith("select") && !trimmed.startsWith("show") && !trimmed.startsWith("describe") && !trimmed.startsWith("explain")) {
            throw new IllegalArgumentException("Only SELECT / SHOW / DESCRIBE / EXPLAIN queries are allowed.");
        }
        return jdbcTemplate.queryForList(sql);
    }

    private void validateDbName(String name) {
        if (name == null || !DB_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid database name: " + name);
        }
    }
}
