package com.stockceram.service.impl;

import com.stockceram.dto.request.SaleRequest;
import com.stockceram.dto.response.SaleResponse;
import com.stockceram.entity.*;
import com.stockceram.exception.BusinessException;
import com.stockceram.exception.InsufficientStockException;
import com.stockceram.exception.ResourceNotFoundException;
import com.stockceram.repository.*;
import com.stockceram.service.SaleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class SaleServiceImpl implements SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final StockMovementRepository stockMovementRepository;
    private final CustomerRepository customerRepository;
    private final CreditPaymentRepository creditPaymentRepository;
    private final InvoicePdfService invoicePdfService;

    @Value("${stockceram.app.store.name:StockCeram Pro}")
    private String storeName;

    @Override
    public SaleResponse createSale(SaleRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User cashier = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé"));

        // Resolve customer (by ID if provided, otherwise by phone for walk-in)
        Customer customer = null;
        if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Client non trouvé: " + request.getCustomerId()));
        }

        // Build sale
        Sale sale = Sale.builder()
                .invoiceNumber(generateInvoiceNumber())
                .saleDate(LocalDateTime.now())
                .cashier(cashier)
                .customer(customer)
                .clientName(customer != null ? customer.getName() : request.getClientName())
                .clientPhone(customer != null ? customer.getPhone() : request.getClientPhone())
                .discountPercent(request.getDiscountPercent() != null ? request.getDiscountPercent() : BigDecimal.ZERO)
                .taxPercent(request.getTaxPercent() != null ? request.getTaxPercent() : new BigDecimal("20.00"))
                .amountPaid(request.getAmountPaid() != null ? request.getAmountPaid() : BigDecimal.ZERO)
                .paymentMethod(request.getPaymentMethod())
                .notes(request.getNotes())
                .status(Sale.SaleStatus.COMPLETED)
                .build();

        // Determine margin to apply (customer's margin overrides product default)
        BigDecimal customerMargin = (customer != null && customer.getDefaultMarginPercent() != null)
                ? customer.getDefaultMarginPercent()
                : null;

        // Add items and decrement stock
        for (SaleRequest.SaleItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Produit non trouvé avec l'ID: " + itemReq.getProductId()));

            if (!product.isActive()) {
                throw new BusinessException(
                        "Le produit '" + product.getName() + "' est désactivé", "PRODUCT_INACTIVE");
            }
            if (product.getQuantityInStock().compareTo(itemReq.getQuantity()) < 0) {
                throw new InsufficientStockException(
                        product.getName(), product.getQuantityInStock(), itemReq.getQuantity());
            }

            // Determine unit price: explicit override > customer margin > product selling price
            BigDecimal unitPrice;
            if (itemReq.getUnitPrice() != null && itemReq.getUnitPrice().compareTo(BigDecimal.ZERO) > 0) {
                unitPrice = itemReq.getUnitPrice();
            } else if (customerMargin != null) {
                // purchasePrice * (1 + margin/100)
                unitPrice = product.getPurchasePrice()
                        .multiply(BigDecimal.ONE.add(
                                customerMargin.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)))
                        .setScale(2, RoundingMode.HALF_UP);
            } else {
                unitPrice = product.getSellingPrice();
            }

            SaleItem item = SaleItem.builder()
                    .product(product)
                    .productName(product.getName())
                    .productReference(product.getReference())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(unitPrice)
                    .discountPercent(itemReq.getDiscountPercent() != null
                            ? itemReq.getDiscountPercent() : BigDecimal.ZERO)
                    .unitType(product.getUnitType())
                    .build();

            item.calculateLineTotal();
            sale.addItem(item);

            // Decrement stock
            BigDecimal stockBefore = product.getQuantityInStock();
            BigDecimal stockAfter  = stockBefore.subtract(itemReq.getQuantity());
            product.setQuantityInStock(stockAfter);
            productRepository.save(product);

            // Record movement
            StockMovement movement = StockMovement.builder()
                    .product(product)
                    .movementType(StockMovement.MovementType.SALE)
                    .quantity(itemReq.getQuantity())
                    .quantityBefore(stockBefore)
                    .quantityAfter(stockAfter)
                    .movementDate(LocalDateTime.now())
                    .reference(sale.getInvoiceNumber())
                    .reason("Vente")
                    .performedBy(cashier)
                    .build();
            stockMovementRepository.save(movement);
        }

        sale.recalculateTotals();

        // Validate payment: non-credit sales must be fully paid
        if (sale.getAmountPaid().compareTo(sale.getTotalAmount()) < 0
                && sale.getPaymentMethod() != Sale.PaymentMethod.CREDIT) {
            throw new BusinessException(
                    "Montant payé insuffisant. Total: " + sale.getTotalAmount()
                    + " MAD, Payé: " + sale.getAmountPaid() + " MAD",
                    "INSUFFICIENT_PAYMENT");
        }

        sale = saleRepository.save(sale);

        // Record initial credit instalment (if advance was paid)
        if (sale.getPaymentMethod() == Sale.PaymentMethod.CREDIT
                && sale.getAmountPaid().compareTo(BigDecimal.ZERO) > 0) {
            CreditPayment cp = CreditPayment.builder()
                    .sale(sale)
                    .amountPaid(sale.getAmountPaid())
                    .remainingAfter(sale.getRemainingAmount())
                    .paymentDate(LocalDateTime.now())
                    .notes("Avance initiale")
                    .build();
            creditPaymentRepository.save(cp);
        }

        // Update customer total debt
        if (customer != null && sale.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0) {
            customer.setTotalDebt(customer.getTotalDebt().add(sale.getRemainingAmount()));
            customerRepository.save(customer);
        }

        log.info("Sale created: {} by {} — Total: {} MAD — Remaining: {} MAD",
                sale.getInvoiceNumber(), username, sale.getTotalAmount(), sale.getRemainingAmount());

        return mapToResponse(sale);
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponse findById(Long id) {
        return mapToResponse(findSaleOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponse findByInvoiceNumber(String invoiceNumber) {
        Sale sale = saleRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Facture non trouvée: " + invoiceNumber));
        return mapToResponse(sale);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaleResponse> findAll(Pageable pageable) {
        return saleRepository.findAll(pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SaleResponse> findByDateRange(LocalDate from, LocalDate to) {
        return saleRepository.findSalesInRange(
                from.atStartOfDay(),
                to.plusDays(1).atStartOfDay()
        ).stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    public void cancelSale(Long id) {
        Sale sale = findSaleOrThrow(id);

        if (sale.getStatus() == Sale.SaleStatus.CANCELLED) {
            throw new BusinessException("Cette vente est déjà annulée", "ALREADY_CANCELLED");
        }

        // Restore stock
        for (SaleItem item : sale.getItems()) {
            Product product = item.getProduct();
            BigDecimal stockBefore = product.getQuantityInStock();
            BigDecimal stockAfter  = stockBefore.add(item.getQuantity());
            product.setQuantityInStock(stockAfter);
            productRepository.save(product);

            String username = SecurityContextHolder.getContext().getAuthentication().getName();
            User user = userRepository.findByUsername(username).orElse(null);

            StockMovement movement = StockMovement.builder()
                    .product(product)
                    .movementType(StockMovement.MovementType.RETURN)
                    .quantity(item.getQuantity())
                    .quantityBefore(stockBefore)
                    .quantityAfter(stockAfter)
                    .movementDate(LocalDateTime.now())
                    .reference(sale.getInvoiceNumber())
                    .reason("Annulation vente")
                    .performedBy(user)
                    .build();
            stockMovementRepository.save(movement);
        }

        // Restore customer debt if credit sale had remaining balance
        if (sale.getCustomer() != null && sale.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0) {
            Customer customer = sale.getCustomer();
            BigDecimal newDebt = customer.getTotalDebt().subtract(sale.getRemainingAmount()).max(BigDecimal.ZERO);
            customer.setTotalDebt(newDebt);
            customerRepository.save(customer);
        }

        sale.setStatus(Sale.SaleStatus.CANCELLED);
        saleRepository.save(sale);
        log.info("Sale cancelled: {}", sale.getInvoiceNumber());
    }

    @Override
    public byte[] generateInvoicePdf(Long saleId) {
        Sale sale = findSaleOrThrow(saleId);
        return invoicePdfService.generate(sale);
    }

    // --- Private helpers ---

    private Sale findSaleOrThrow(Long id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vente non trouvée avec l'ID: " + id));
    }

    private String generateInvoiceNumber() {
        String prefix = "FC" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String max = saleRepository.findMaxInvoiceNumberByPrefix(prefix).orElse(null);
        int nextSeq = 1;
        if (max != null && max.startsWith(prefix)) {
            try {
                nextSeq = Integer.parseInt(max.substring(prefix.length())) + 1;
            } catch (NumberFormatException e) {
                nextSeq = 1;
            }
        }
        return prefix + String.format("%04d", nextSeq);
    }

    public SaleResponse mapToResponse(Sale sale) {
        SaleResponse r = new SaleResponse();
        r.setId(sale.getId());
        r.setInvoiceNumber(sale.getInvoiceNumber());
        r.setSaleDate(sale.getSaleDate());
        r.setCashierName(sale.getCashier().getFullName());
        if (sale.getCustomer() != null) {
            r.setCustomerId(sale.getCustomer().getId());
            r.setCustomerName(sale.getCustomer().getName());
        }
        r.setClientName(sale.getClientName());
        r.setClientPhone(sale.getClientPhone());
        r.setSubtotal(sale.getSubtotal());
        r.setDiscountPercent(sale.getDiscountPercent());
        r.setDiscountAmount(sale.getDiscountAmount());
        r.setTaxPercent(sale.getTaxPercent());
        r.setTaxAmount(sale.getTaxAmount());
        r.setTotalAmount(sale.getTotalAmount());
        r.setAmountPaid(sale.getAmountPaid());
        r.setChangeAmount(sale.getChangeAmount());
        r.setRemainingAmount(sale.getRemainingAmount());
        r.setPaymentMethod(sale.getPaymentMethod());
        r.setPaymentMethodLabel(sale.getPaymentMethod().getLabel());
        r.setStatus(sale.getStatus());
        r.setNotes(sale.getNotes());
        r.setCreatedAt(sale.getCreatedAt());
        List<SaleResponse.SaleItemResponse> itemResponses = sale.getItems().stream()
                .map(this::mapItemToResponse).collect(Collectors.toList());
        r.setItems(itemResponses);
        return r;
    }

    private SaleResponse.SaleItemResponse mapItemToResponse(SaleItem item) {
        SaleResponse.SaleItemResponse r = new SaleResponse.SaleItemResponse();
        r.setId(item.getId());
        r.setProductId(item.getProduct().getId());
        r.setProductName(item.getProductName());
        r.setProductReference(item.getProductReference());
        r.setQuantity(item.getQuantity());
        r.setUnitPrice(item.getUnitPrice());
        r.setDiscountPercent(item.getDiscountPercent());
        r.setDiscountAmount(item.getDiscountAmount());
        r.setLineTotal(item.getLineTotal());
        r.setUnitType(item.getUnitType());
        r.setUnitTypeLabel(item.getUnitType().getLabel());
        return r;
    }
}
