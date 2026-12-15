package com.tonrui.erp;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan(basePackages = "com.tonrui.erp", annotationClass = Mapper.class)
public class TonRuiErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(TonRuiErpApplication.class, args);
    }
}
