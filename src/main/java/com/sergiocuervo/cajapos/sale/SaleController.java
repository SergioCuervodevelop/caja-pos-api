package com.sergiocuervo.cajapos.sale;

import com.sergiocuervo.cajapos.auth.AuthenticatedUser;
import com.sergiocuervo.cajapos.sale.SaleDtos.RegisterSaleRequest;
import com.sergiocuervo.cajapos.sale.SaleDtos.SaleResponse;
import com.sergiocuervo.cajapos.sale.SaleDtos.VoidSaleRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse register(@Valid @RequestBody RegisterSaleRequest request, @AuthenticationPrincipal Jwt jwt) {
        return saleService.register(AuthenticatedUser.from(jwt), request);
    }

    /** Ventas de la caja abierta del usuario, la más reciente primero. */
    @GetMapping("/current-session")
    public List<SaleResponse> currentSession(@AuthenticationPrincipal Jwt jwt) {
        return saleService.listCurrentSession(AuthenticatedUser.from(jwt));
    }

    @GetMapping("/{id}")
    public SaleResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return saleService.get(id, AuthenticatedUser.from(jwt));
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasRole('ADMIN')")
    public SaleResponse voidSale(@PathVariable Long id, @Valid @RequestBody VoidSaleRequest request) {
        return saleService.voidSale(id, request.reason());
    }
}
