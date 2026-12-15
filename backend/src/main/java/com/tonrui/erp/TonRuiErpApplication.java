package com.tonrui.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.tonrui.erp.**.mapper")
public class TonRuiErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(TonRuiErpApplication.class, args);
    }
}
