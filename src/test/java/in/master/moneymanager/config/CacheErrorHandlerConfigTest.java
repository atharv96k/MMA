package in.master.moneymanager.config;

import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CacheErrorHandlerConfigTest {

    @Test
    void cacheFailuresAreHandledWithoutFailingRequests() {
        Cache cache = mock(Cache.class);
        when(cache.getName()).thenReturn("categories");
        CacheErrorHandler handler = new CacheErrorHandlerConfig().cacheErrorHandler();
        RuntimeException cacheFailure = new IllegalStateException("Cache unavailable");

        assertDoesNotThrow(() -> handler.handleCacheGetError(cacheFailure, cache, "key"));
        assertDoesNotThrow(() -> handler.handleCachePutError(cacheFailure, cache, "key", "value"));
        assertDoesNotThrow(() -> handler.handleCacheEvictError(cacheFailure, cache, "key"));
        assertDoesNotThrow(() -> handler.handleCacheClearError(cacheFailure, cache));
    }
}
