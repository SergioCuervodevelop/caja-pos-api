package com.sergiocuervo.cajapos.sale;

import com.sergiocuervo.cajapos.auth.AuthenticatedUser;
import com.sergiocuervo.cajapos.cashsession.CashSession;
import com.sergiocuervo.cajapos.cashsession.CashSessionRepository;
import com.sergiocuervo.cajapos.cashsession.CashSessionStatus;
import com.sergiocuervo.cajapos.product.Product;
import com.sergiocuervo.cajapos.product.ProductRepository;
import com.sergiocuervo.cajapos.sale.Sale.SaleLine;
import com.sergiocuervo.cajapos.sale.SaleDtos.RegisterSaleRequest;
import com.sergiocuervo.cajapos.sale.SaleDtos.SaleLineRequest;
import com.sergiocuervo.cajapos.sale.SaleDtos.SaleResponse;
import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.NotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final CashSessionRepository cashSessionRepository;
    private final ProductRepository productRepository;

    public SaleService(SaleRepository saleRepository, CashSessionRepository cashSessionRepository,
                       ProductRepository productRepository) {
        this.saleRepository = saleRepository;
        this.cashSessionRepository = cashSessionRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public SaleResponse register(AuthenticatedUser user, RegisterSaleRequest request) {
        CashSession session = openSessionOf(user);

        // Una sola consulta para todos los productos de la venta
        Set<Long> productIds = request.items().stream().map(SaleLineRequest::productId).collect(Collectors.toSet());
        Map<Long, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<SaleLine> lines = request.items().stream()
                .map(line -> new SaleLine(findIn(products, line.productId()), line.quantity()))
                .toList();

        Sale sale = Sale.register(session, session.getCashier(), lines, request.paymentMethod(),
                request.amountReceived());
        return SaleResponse.from(saleRepository.save(sale));
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long id, AuthenticatedUser user) {
        Sale sale = find(id);
        if (!user.isAdmin() && !sale.getCashier().getId().equals(user.id())) {
            throw new AccessDeniedException("La venta " + id + " es de otro cajero");
        }
        return SaleResponse.from(sale);
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> listCurrentSession(AuthenticatedUser user) {
        CashSession session = openSessionOf(user);
        return saleRepository.findBySessionIdOrderByCreatedAtDesc(session.getId()).stream()
                .map(SaleResponse::from)
                .toList();
    }

    @Transactional
    public SaleResponse voidSale(Long id, String reason) {
        Sale sale = find(id);
        sale.voidSale(reason);
        return SaleResponse.from(sale);
    }

    private CashSession openSessionOf(AuthenticatedUser user) {
        return cashSessionRepository.findByCashierIdAndStatus(user.id(), CashSessionStatus.OPEN)
                .orElseThrow(() -> new BusinessRuleException("Debes abrir la caja antes de registrar ventas"));
    }

    private Sale find(Long id) {
        return saleRepository.findWithItemsById(id)
                .orElseThrow(() -> new NotFoundException("No existe la venta " + id));
    }

    private static Product findIn(Map<Long, Product> products, Long productId) {
        Product product = products.get(productId);
        if (product == null) {
            throw new NotFoundException("No existe el producto " + productId);
        }
        return product;
    }
}
