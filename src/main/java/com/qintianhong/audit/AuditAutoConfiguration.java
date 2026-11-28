package com.qintianhong.audit;

import java.util.Arrays;

import com.fasterxml.jackson.databind.ObjectMapper;
import javax.sql.DataSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnProperty(prefix = "qth.audit", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AuditProperties.class)
public class AuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuditMasker auditMasker(AuditProperties properties) {
        return new AuditMasker(properties.getMaskFields());
    }

    @Bean
    @ConditionalOnMissingBean
    public OperatorProvider operatorProvider(AuditProperties properties) {
        String mdcKey = properties.getOperatorMdcKey();
        return () -> {
            String operator = MDC.get(mdcKey);
            if (operator == null) {
                operator = MDC.get("userId");
            }
            return operator == null ? "anonymous" : operator;
        };
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditArgumentFormatter auditArgumentFormatter(ObjectProvider<ObjectMapper> objectMapper) {
        ObjectMapper mapper = objectMapper.getIfAvailable(ObjectMapper::new);
        return values -> {
            if (values == null || values.length == 0) {
                return "[]";
            }
            try {
                return mapper.writeValueAsString(Arrays.asList(values));
            } catch (Exception exception) {
                return Arrays.toString(values);
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditDispatcher auditDispatcher(AuditStore store, AuditProperties properties) {
        return new AuditDispatcher(store, properties.getQueueCapacity(),
                properties.getBatchSize(), properties.getFlushIntervalMs());
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditLogAspect auditLogAspect(AuditDispatcher dispatcher, AuditMasker masker,
                                         OperatorProvider operatorProvider, AuditArgumentFormatter formatter) {
        return new AuditLogAspect(dispatcher, masker, operatorProvider, formatter);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({JdbcTemplate.class, DataSource.class})
    @ConditionalOnBean(DataSource.class)
    @ConditionalOnProperty(prefix = "qth.audit", name = "store", havingValue = "jdbc", matchIfMissing = true)
    static class JdbcStoreConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public AuditStore jdbcAuditStore(JdbcTemplate jdbcTemplate, AuditProperties properties) {
            return new JdbcAuditStore(jdbcTemplate, properties.getTable(), properties.getMaxPayloadLength());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingBean(AuditStore.class)
    static class LoggingStoreConfiguration {

        @Bean
        public AuditStore loggingAuditStore() {
            return new LoggingAuditStore();
        }
    }
}
