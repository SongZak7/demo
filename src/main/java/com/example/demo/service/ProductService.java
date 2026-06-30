package com.example.demo.service;

import com.example.demo.entity.Product;
import com.example.demo.lock.RedisLockHelper;
import com.example.demo.repository.ProductRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

@Service
public class ProductService {

    private static final String CACHE_KEY = "product:";
    private static final String LOCK_KEY = "lock:product:";

    private final ProductRepository productRepository;
    private final StringRedisTemplate redisTemplate;
    private final RedisLockHelper lockHelper;

    public ProductService(ProductRepository productRepository,
                          StringRedisTemplate redisTemplate,
                          RedisLockHelper lockHelper) {
        this.productRepository = productRepository;
        this.redisTemplate = redisTemplate;
        this.lockHelper = lockHelper;
    }

    public List<Product> listAll() {
        return productRepository.findAll();
    }

    /** 读缓存：String 类型存库存快照 */
    public Product getById(Long id) {
        return productRepository.findById(id).map(p -> {
            String cacheStock = redisTemplate.opsForValue().get(CACHE_KEY + id);
            if (cacheStock != null) {
                p.setStock(Integer.parseInt(cacheStock));
            } else {
                redisTemplate.opsForValue().set(CACHE_KEY + id, String.valueOf(p.getStock()));
            }
            return p;
        }).orElse(null);
    }

    @Transactional
    public Product create(String name, Integer stock) {
        Product product = productRepository.save(new Product(name, stock));
        redisTemplate.opsForValue().set(CACHE_KEY + product.getId(), String.valueOf(stock));
        // Hash 类型：存商品详情
        redisTemplate.opsForHash().put("product:info", String.valueOf(product.getId()), name);
        return product;
    }

    /** 扣库存：Redis 分布式锁 + @Transactional 数据库事务 */
    @Transactional
    public Product deductStock(Long id, int amount) {
        String lockKey = LOCK_KEY + id;
        String token = lockHelper.tryLock(lockKey, Duration.ofSeconds(10));
        if (token == null) {
            throw new RuntimeException("系统繁忙，请稍后重试");
        }
        try {
            Product product = productRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("商品不存在"));
            if (product.getStock() < amount) {
                throw new RuntimeException("库存不足");
            }
            product.setStock(product.getStock() - amount);
            Product saved = productRepository.save(product);
            redisTemplate.opsForValue().set(CACHE_KEY + id, String.valueOf(saved.getStock()));
            return saved;
        } finally {
            lockHelper.unlock(lockKey, token);
        }
    }
}
