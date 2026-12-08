package com.sergiocuervo.cajapos.cashsession;

import com.sergiocuervo.cajapos.auth.AuthenticatedUser;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.CashSessionReport;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.CashSessionResponse;
import com.sergiocuervo.cajapos.cashsession.CashSessionDtos.PaymentMethodTotal;
import com.sergiocuervo.cajapos.sale.PaymentMethod;
import com.sergiocuervo.cajapos.sale.SaleRepository;
import com.sergiocuervo.cajapos.sale.SaleRepository.PaymentSummary;
import com.sergiocuervo.cajapos.sale.SaleStatus;
import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.Money;
import com.sergiocuervo.cajapos.shared.NotFoundException;
import com.sergiocuervo.cajapos.user.User;
import com.sergiocuervo.cajapos.user.UserService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CashSessionService {

    private final CashSessionRepository cashSessionRepository;
    private final SaleRepository saleRepository;
    private final UserService userService;

    public CashSessionService(CashSessionRepository cashSessionRepository, SaleRepository saleRepository,
                              UserService userService) {
        this.cashSessionRepository = cashSessionRepository;
        this.saleRepository = saleRepository;
        this.userService = userService;
    }

    @Transactional
    public CashSessionReport open(AuthenticatedUser user, BigDecimal openingAmount) {
        User cashier = userService.getActiveUser(user.id());
        if (cashSessionRepository.existsByCashierIdAndStatus(cashier.getId(), CashSessionStatus.OPEN)) {
            throw new BusinessRuleException("Ya tienes una caja abierta; ciérrala antes de abrir otra");
        }
        CashSession session = cashSessionRepository.save(CashSession.open(cashier, openingAmount));
        return report(session);
    }

    @Transactional(readOnly = true)
    public CashSessionReport current(AuthenticatedUser user) {
        return report(findOpen(user.id()));
    }

    @Transactional
    public CashSessionReport close(AuthenticatedUser user, BigDecimal countedAmount) {
        CashSession session = findOpen(user.id());
        session.close(countedAmount, cashSalesTotal(session.getId()));
        return report(session);
    }

    @Transactional(readOnly = true)
    public CashSessionReport report(Long sessionId, AuthenticatedUser user) {
        CashSession session = cashSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("No existe la caja " + sessionId));
        if (!user.isAdmin() && !session.belongsTo(user.id())) {
            throw new AccessDeniedException("La caja " + sessionId + " es de otro cajero");
        }
        return report(session);
    }

    @Transactional(readOnly = true)
    public List<CashSessionResponse> list() {
        return cashSessionRepository.findAllByOrderByOpenedAtDesc().stream()
                .map(CashSessionResponse::from)
                .toList();
    }

    private CashSession findOpen(Long cashierId) {
        return cashSessionRepository.findByCashierIdAndStatus(cashierId, CashSessionStatus.OPEN)
                .orElseThrow(() -> new NotFoundException("No tienes una caja abierta"));
    }

    private BigDecimal cashSalesTotal(Long sessionId) {
        return saleRepository.summarize(sessionId, SaleStatus.COMPLETED).stream()
                .filter(summary -> summary.getMethod() == PaymentMethod.CASH)
                .map(PaymentSummary::getTotal)
                .findFirst()
                .orElse(Money.ZERO);
    }

    private CashSessionReport report(CashSession session) {
        Map<PaymentMethod, PaymentSummary> summaries = saleRepository
                .summarize(session.getId(), SaleStatus.COMPLETED).stream()
                .collect(Collectors.toMap(PaymentSummary::getMethod, Function.identity()));

        // Se listan todos los medios de pago, también los que no tuvieron ventas
        List<PaymentMethodTotal> byMethod = Arrays.stream(PaymentMethod.values())
                .map(method -> {
                    PaymentSummary summary = summaries.get(method);
                    return summary == null
                            ? new PaymentMethodTotal(method, 0, Money.ZERO)
                            : new PaymentMethodTotal(method, summary.getCount(), Money.of(summary.getTotal()));
                })
                .toList();

        long salesCount = byMethod.stream().mapToLong(PaymentMethodTotal::count).sum();
        BigDecimal salesTotal = byMethod.stream().map(PaymentMethodTotal::total).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal cashTotal = byMethod.stream()
                .filter(total -> total.method() == PaymentMethod.CASH)
                .map(PaymentMethodTotal::total)
                .findFirst().orElse(Money.ZERO);
        long voided = saleRepository.countBySessionIdAndStatus(session.getId(), SaleStatus.VOIDED);

        BigDecimal expectedCash = session.isOpen() ? session.expectedCash(cashTotal) : session.getExpectedAmount();

        return new CashSessionReport(session.getId(), session.getCashier().getUsername(), session.getStatus(),
                session.getOpenedAt(), session.getClosedAt(), session.getOpeningAmount(),
                salesCount, voided, salesTotal, byMethod,
                expectedCash, session.getCountedAmount(), session.getDifference());
    }
}
