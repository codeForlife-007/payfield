package com.payroll.employee.cache;

import com.payroll.employee.service.EmployeeDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class DirectoryCacheInvalidation {
    private static final Logger log = LoggerFactory.getLogger(DirectoryCacheInvalidation.class);
    private final CacheManager caches;

    public DirectoryCacheInvalidation(CacheManager caches) {
        this.caches = caches;
    }

    @TransactionalEventListener
    public void onChange(EmployeeDirectory.Changed change) {
        try {
            caches.getCache(EmployeeDirectory.CACHE).evictIfPresent(change.previous().toString());
        } catch (RuntimeException ex) {
            // The new database revision makes the old entry unreachable until its TTL expires.
            log.warn("Employee cache eviction failed ({})", ex.getClass().getSimpleName());
        }
    }
}
