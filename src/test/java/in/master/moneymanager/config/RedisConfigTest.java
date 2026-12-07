package in.master.moneymanager.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.cache.CacheAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Configuration;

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
                .withPropertyValues("spring.cache.type=redis")
                .run(context -> {
                    assertThat(context).hasSingleBean(CacheManager.class);
                    assertThat(context.getBean(CacheManager.class).getClass().getName())
                            .isEqualTo("org.springframework.data.redis.cache.RedisCacheManager");
                });
    }
}
