package com.sergiocuervo.cajapos.product;

import com.sergiocuervo.cajapos.product.ProductDtos.CreateProductRequest;
import com.sergiocuervo.cajapos.product.ProductDtos.ProductResponse;
import com.sergiocuervo.cajapos.product.ProductDtos.UpdateProductRequest;
import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> search(String name) {
        List<Product> products = StringUtils.hasText(name)
                ? productRepository.findByNameContainingIgnoreCaseOrderByNameAsc(name.trim())
                : productRepository.findAllByOrderByNameAsc();
        return products.stream().map(ProductResponse::from).toList();
    }

    /** Lo usa el lector de código de barras de la caja. */
    @Transactional(readOnly = true)
    public ProductResponse getByCode(String code) {
        return productRepository.findByCode(code)
                .map(ProductResponse::from)
                .orElseThrow(() -> new NotFoundException("No existe un producto con código " + code));
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        if (productRepository.existsByCode(request.code())) {
            throw new BusinessRuleException("Ya existe un producto con código " + request.code());
        }
        Product product = new Product(request.code(), request.name(), request.price(), request.stock());
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request) {
        Product product = get(id);
        product.update(request.name(), request.price(), request.active());
        return ProductResponse.from(product);
    }

    /** Ajuste manual de inventario (por ejemplo después de un conteo físico). */
    @Transactional
    public ProductResponse adjustStock(Long id, int stock) {
        Product product = get(id);
        product.adjustStock(stock);
        return ProductResponse.from(product);
    }

    private Product get(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("No existe el producto " + id));
    }
}
