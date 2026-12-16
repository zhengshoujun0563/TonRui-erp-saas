package com.shengyitong.erp;

import com.shengyitong.erp.platform.service.PlatformOperatorProperties;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PlatformOperatorProperties.class)
@MapperScan(basePackages = "com.shengyitong.erp", annotationClass = Mapper.class)
public class ShengYiTongErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShengYiTongErpApplication.class, args);
    }
}
