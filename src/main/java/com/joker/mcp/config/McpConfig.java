package com.joker.mcp.config;

import org.springframework.context.annotation.Configuration;

/**
 * MCP 服务器配置类。
 * 当前使用 @McpTool 注解 + 自动扫描注册工具，无需手动注册 ToolCallbackProvider。
 * 若注解扫描器不生效，可取消下方注释，使用 MethodToolCallbackProvider 手动注册。
 */
@Configuration
public class McpConfig {

    // 备用方案：如果 @McpTool 注解扫描器不生效，取消以下注释
    // @Bean
    // public ToolCallbackProvider databaseToolsProvider(DatabaseTools databaseTools) {
    //     return MethodToolCallbackProvider.builder()
    //             .toolObjects(databaseTools)
    //             .build();
    // }
}
