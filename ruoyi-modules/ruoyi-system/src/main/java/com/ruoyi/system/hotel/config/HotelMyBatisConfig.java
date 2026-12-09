package com.ruoyi.system.hotel.config;

import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 酒店模块 MyBatis 配置：开启下划线到驼峰自动映射，
 * 使 XML 中可以直接使用 resultType，无需为每张表写 resultMap。
 * 若依原有 Mapper 均显式声明 resultMap，不受影响。
 */
@Configuration
public class HotelMyBatisConfig
{
    @Bean
    public ConfigurationCustomizer hotelConfigurationCustomizer()
    {
        return configuration -> configuration.setMapUnderscoreToCamelCase(true);
    }
}
