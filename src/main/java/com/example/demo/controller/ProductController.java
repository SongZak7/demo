package com.example.demo.controller;

import com.example.demo.entity.Product;
import com.example.demo.service.ProductService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<Product> list() {
        return productService.listAll();
    }

    @GetMapping("/{id}")
    public Product get(@PathVariable Long id) {
        Product product = productService.getById(id);
        if (product == null) {
            throw new RuntimeException("商品不存在");
        }
        return product;
    }

    @PostMapping
    public Product create(@RequestBody Map<String, Object> body) {
        String name = (String) body.get("name");
        int stock = ((Number) body.get("stock")).intValue();
        return productService.create(name, stock);
    }

    @PostMapping("/{id}/deduct")
    public Product deduct(@PathVariable Long id, @RequestParam(defaultValue = "1") int amount) {
        return productService.deductStock(id, amount);
    }
}
