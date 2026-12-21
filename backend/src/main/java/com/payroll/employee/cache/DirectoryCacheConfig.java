package com.payroll.employee.cache;

import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.service.EmployeeDirectory;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableCaching
public class DirectoryCacheConfig implements CachingConfigurer {
    private static final Logger log = LoggerFactory.getLogger(DirectoryCacheConfig.class);

    @Bean
    RedisCacheManager directoryCacheManager(RedisConnectionFactory factory, ObjectMapper mapper,
            @Value("${payfield.directory.ttl}") Duration ttl) {
        var type = mapper.getTypeFactory().constructCollectionType(List.class, EmployeeResponse.class);
        var serializer = new JacksonJsonRedisSerializer<List<EmployeeResponse>>(mapper, type);
        var config = RedisCacheConfiguration.defaultCacheConfig()
            .computePrefixWith(name -> "payfield:" + name + ":")
            .serializeValuesWith(SerializationPair.fromSerializer(serializer))
            .disableCachingNullValues()
            .entryTtl(ttl);
        return RedisCacheManager.builder(factory).enableStatistics()
            .withInitialCacheConfigurations(Map.of(EmployeeDirectory.CACHE, config))
            .disableCreateOnMissingCache().build();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            private void failed(String operation, RuntimeException ex) {
                log.warn("Employee cache {} failed ({})", operation, ex.getClass().getSimpleName());
            }

            public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
                failed("read", ex);
            }

            public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
                failed("write", ex);
            }

            public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
                failed("eviction", ex);
            }

            public void handleCacheClearError(RuntimeException ex, Cache cache) {
                failed("clear", ex);
            }
        };
    }
}
