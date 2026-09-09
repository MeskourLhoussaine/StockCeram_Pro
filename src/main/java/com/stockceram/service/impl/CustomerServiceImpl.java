package com.stockceram.service.impl;

import com.stockceram.dto.request.CustomerRequest;
import com.stockceram.dto.response.CustomerResponse;
import com.stockceram.entity.CreditPayment;
import com.stockceram.entity.Customer;
import com.stockceram.entity.Sale;
import com.stockceram.exception.BusinessException;
import com.stockceram.exception.ResourceNotFoundException;
import com.stockceram.repository.CreditPaymentRepository;
import com.stockceram.repository.CustomerRepository;
import com.stockceram.repository.SaleRepository;
import com.stockceram.service.CustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final CreditPaymentRepository creditPaymentRepository;
    private final SaleRepository saleRepository;

    @Override
    public CustomerResponse create(CustomerRequest request) {
        if (request.getPhone() != null && !request.getPhone().isBlank()
                && customerRepository.existsByPhone(request.getPhone().trim())) {
            throw new BusinessException(
                    "Un client avec le téléphone " + request.getPhone() + " existe déjà",
                    "DUPLICATE_PHONE");
        }
        Customer customer = Customer.builder()
                .name(request.getName().trim())
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .email(request.getEmail())
                .address(request.getAddress())
                .defaultMarginPercent(request.getDefaultMarginPercent())
                .build();
        customer = customerRepository.save(customer);
        log.info("Customer created: {} ({})", customer.getName(), customer.getPhone());
        return mapToResponse(customer);
    }

    @Override
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = findOrThrow(id);
        // Check phone uniqueness only if changed
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            String newPhone = request.getPhone().trim();
            if (!newPhone.equals(customer.getPhone()) && customerRepository.existsByPhone(newPhone)) {
                throw new BusinessException(
                        "Un client avec le téléphone " + newPhone + " existe déjà",
                        "DUPLICATE_PHONE");
            }
            customer.setPhone(newPhone);
        }
        customer.setName(request.getName().trim());
        customer.setEmail(request.getEmail());
        customer.setAddress(request.getAddress());
        customer.setDefaultMarginPercent(request.getDefaultMarginPercent());
        if (request.getActive() != null) {
            customer.setActive(request.getActive());
        }
        return mapToResponse(customerRepository.save(customer));
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return mapToResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerResponse> findAll() {
        return customerRepository.findAllActiveOrdered().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerResponse> search(String query, Pageable pageable) {
        return customerRepository.search(query, pageable).map(this::mapToResponse);
    }

    @Override
    public CustomerResponse addCreditPayment(Long saleId, BigDecimal amount, String notes) {
        Sale sale = saleRepository.findById(saleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vente non trouvée: " + saleId));

        if (sale.getPaymentMethod() != Sale.PaymentMethod.CREDIT) {
            throw new BusinessException("Cette vente n'est pas une vente à crédit", "NOT_CREDIT_SALE");
        }
        if (sale.getRemainingAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Cette vente est déjà entièrement réglée", "ALREADY_PAID");
        }
        if (amount.compareTo(sale.getRemainingAmount()) > 0) {
            throw new BusinessException(
                    "Montant supérieur au solde restant: " + sale.getRemainingAmount() + " MAD",
                    "OVERPAYMENT");
        }

        BigDecimal newAmountPaid  = sale.getAmountPaid().add(amount);
        BigDecimal newRemaining   = sale.getRemainingAmount().subtract(amount);

        sale.setAmountPaid(newAmountPaid);
        sale.setRemainingAmount(newRemaining);
        if (newRemaining.compareTo(BigDecimal.ZERO) == 0) {
            sale.setChangeAmount(BigDecimal.ZERO);
        }
        saleRepository.save(sale);

        // Record instalment
        CreditPayment cp = CreditPayment.builder()
                .sale(sale)
                .amountPaid(amount)
                .remainingAfter(newRemaining)
                .paymentDate(LocalDateTime.now())
                .notes(notes)
                .build();
        creditPaymentRepository.save(cp);

        // Update customer total debt
        Customer customer = sale.getCustomer();
        if (customer != null) {
            BigDecimal newDebt = customer.getTotalDebt().subtract(amount).max(BigDecimal.ZERO);
            customer.setTotalDebt(newDebt);
            customerRepository.save(customer);
            log.info("Credit payment {} MAD for sale {} — remaining {} MAD — customer debt {} MAD",
                    amount, sale.getInvoiceNumber(), newRemaining, newDebt);
            return mapToResponse(customer);
        }

        return null;
    }

    // --- Helpers ---

    private Customer findOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client non trouvé: " + id));
    }

    public CustomerResponse mapToResponse(Customer c) {
        CustomerResponse r = new CustomerResponse();
        r.setId(c.getId());
        r.setName(c.getName());
        r.setPhone(c.getPhone());
        r.setEmail(c.getEmail());
        r.setAddress(c.getAddress());
        r.setDefaultMarginPercent(c.getDefaultMarginPercent());
        r.setTotalDebt(c.getTotalDebt());
        r.setActive(c.isActive());
        r.setCreatedAt(c.getCreatedAt());
        return r;
    }
}
