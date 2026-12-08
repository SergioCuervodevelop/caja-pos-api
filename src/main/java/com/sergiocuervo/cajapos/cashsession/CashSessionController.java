package com.sergiocuervo.cajapos.cashsession;

import com.sergiocuervo.cajapos.auth.AuthenticatedUser;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.CashSessionReport;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.CashSessionResponse;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.CloseCashSessionRequest;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.OpenCashSessionRequest;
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
@RequestMapping("/api/cash-sessions")
public class CashSessionController {

    private final CashSessionService cashSessionService;

    public CashSessionController(CashSessionService cashSessionService) {
        this.cashSessionService = cashSessionService;
    }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    public CashSessionReport open(@Valid @RequestBody OpenCashSessionRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return cashSessionService.open(AuthenticatedUser.from(jwt), request.openingAmount());
    }

    @GetMapping("/current")
    public CashSessionReport current(@AuthenticationPrincipal Jwt jwt) {
        return cashSessionService.current(AuthenticatedUser.from(jwt));
    }

    @PostMapping("/current/close")
    public CashSessionReport close(@Valid @RequestBody CloseCashSessionRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return cashSessionService.close(AuthenticatedUser.from(jwt), request.countedAmount());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashSessionResponse> list() {
        return cashSessionService.list();
    }

    @GetMapping("/{id}/report")
    public CashSessionReport report(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return cashSessionService.report(id, AuthenticatedUser.from(jwt));
    }
}
