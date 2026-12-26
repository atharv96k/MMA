package in.master.moneymanager.config;

import in.master.moneymanager.dto.CategoryDTO;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.cache.CacheAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RedisConfigTest {

    @Configuration
    @EnableCaching
    static class CachingTestConfiguration {
    }

    @Test
    void simpleCacheDoesNotRequireRedis() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        CacheAutoConfiguration.class,
                        RedisAutoConfiguration.class))
                .withUserConfiguration(RedisConfig.class, CachingTestConfiguration.class)
                .withPropertyValues("spring.cache.type=simple")
                .run(context -> {
                    assertThat(context).hasSingleBean(CacheManager.class);
                    assertThat(context.getBean(CacheManager.class))
                            .isInstanceOf(ConcurrentMapCacheManager.class);
                });
    }

    @Test
    void redisCacheCanStillBeEnabledExplicitly() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        CacheAutoConfiguration.class,
                        RedisAutoConfiguration.class))
                .withUserConfiguration(RedisConfig.class, CachingTestConfiguration.class)
                .withPropertyValues(
                        "spring.cache.type=redis",
                        "spring.cache.redis.time-to-live=90000")
                .run(context -> {
                    assertThat(context).hasSingleBean(CacheManager.class);
                    assertThat(context.getBean(CacheManager.class).getClass().getName())
                            .isEqualTo("org.springframework.data.redis.cache.RedisCacheManager");
                    var redisCacheManager =
                            (org.springframework.data.redis.cache.RedisCacheManager) context.getBean(CacheManager.class);
                    assertThat(redisCacheManager.getCacheConfigurations().get("dashboard").getTtl())
                            .isEqualTo(Duration.ofSeconds(30));
                });
    }

    @Test
    void redisSerializerRoundTripsCategoryDtoAndListWithLocalDateTime() {
        var serializer = RedisConfig.createSerializer();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 26, 11, 30, 45);
        CategoryDTO category = CategoryDTO.builder()
                .id(12L)
                .profileId(34L)
                .name("Food")
                .type("expense")
                .createdAt(createdAt)
                .updatedAt(createdAt.plusMinutes(5))
                .build();

        Object restoredValue = serializer.deserialize(serializer.serialize(category));
        assertThat(restoredValue).isInstanceOf(CategoryDTO.class);
        CategoryDTO restoredCategory = (CategoryDTO) restoredValue;
        assertThat(restoredCategory.getCreatedAt()).isEqualTo(category.getCreatedAt());
        assertThat(restoredCategory.getUpdatedAt()).isEqualTo(category.getUpdatedAt());

        Object restoredListValue = serializer.deserialize(serializer.serialize(List.of(category)));
        assertThat(restoredListValue).isInstanceOf(List.class);
        List<?> restoredList = (List<?>) restoredListValue;
        assertThat(restoredList).hasSize(1);
        assertThat(restoredList.get(0)).isInstanceOf(CategoryDTO.class);
        CategoryDTO restoredListCategory = (CategoryDTO) restoredList.get(0);
        assertThat(restoredListCategory.getCreatedAt()).isEqualTo(category.getCreatedAt());
        assertThat(restoredListCategory.getUpdatedAt()).isEqualTo(category.getUpdatedAt());
    }
}
