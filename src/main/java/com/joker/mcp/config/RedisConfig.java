package com.joker.mcp.config;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.stereotype.Component;

/**
 * Redis 连接工厂后置处理器。
 * Lettuce 默认共享本地连接（shareNativeConnection=true），
 * 此时 select() 切换数据库会抛异常。
 * 此处在 Bean 初始化前关闭共享连接，支持 MCP 工具按 dbIndex 切换 0-15 库。
 * 注意：Spring Boot 3.3 无对应 properties 配置项，只能通过代码设置。
 */
@Component
public class RedisConfig implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        if (bean instanceof LettuceConnectionFactory) {
            ((LettuceConnectionFactory) bean).setShareNativeConnection(false);
        }
        return bean;
    }
}
