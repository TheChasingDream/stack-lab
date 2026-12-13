package com.thechasingdream.codertest.config;

import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 全局 Jackson 配置：把 Long 包装类型序列化为字符串，避免雪花 ID 在浏览器 JS 中丢精度。
 *
 * 注意：只注册 Long.class（包装类型），不注册 Long.TYPE（long 基本类型）。
 * 否则 MyBatis-Plus 分页对象 Page 的 total/size/current（都是 long）会被序列化成字符串，破坏前端分页。
 */
@Configuration
public class JacksonConfig {

    @Bean
    public com.fasterxml.jackson.databind.Module longToStringModule() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(Long.class, ToStringSerializer.instance);
        return module;
    }
}
