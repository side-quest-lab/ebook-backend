package com.ebook.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration
@EnableR2dbcRepositories(basePackages = "com.ebook.backend.user.repository")
@EnableTransactionManagement
public class R2DBCConfig {
}
