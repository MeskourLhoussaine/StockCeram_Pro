package com.stockceram.service.impl;

import com.stockceram.dto.request.SupplierRequest;
import com.stockceram.dto.response.SupplierResponse;
import com.stockceram.entity.Supplier;
import com.stockceram.exception.BusinessException;
import com.stockceram.exception.ResourceNotFoundException;
import com.stockceram.repository.SupplierRepository;
import com.stockceram.service.SupplierService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;

    @Override
    public SupplierResponse create(SupplierRequest request) {
        if (supplierRepository.existsByCode(request.getCode())) {
            throw new BusinessException("Le code fournisseur '" + request.getCode() + "' existe déjà", "DUPLICATE_CODE");
        }
        Supplier supplier = mapToEntity(request, new Supplier());
        supplier = supplierRepository.save(supplier);
        log.info("Supplier created: {}", supplier.getCode());
        return mapToResponse(supplier);
    }

    @Override
    public SupplierResponse update(Long id, SupplierRequest request) {
        Supplier supplier = findOrThrow(id);
        if (supplierRepository.existsByCodeAndIdNot(request.getCode(), id)) {
            throw new BusinessException("Le code '" + request.getCode() + "' existe déjà", "DUPLICATE_CODE");
        }
        mapToEntity(request, supplier);
        supplier = supplierRepository.save(supplier);
        return mapToResponse(supplier);
    }

    @Override
    public void delete(Long id) {
        Supplier supplier = findOrThrow(id);
        supplier.setActive(false);
        supplierRepository.save(supplier);
        log.info("Supplier soft-deleted: {}", supplier.getCode());
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierResponse findById(Long id) {
        return mapToResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupplierResponse> findAll(Pageable pageable) {
        return supplierRepository.findByActiveTrue(pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupplierResponse> search(String query, Pageable pageable) {
        return supplierRepository.searchSuppliers(query, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierResponse> findAllActive() {
        return supplierRepository.findByActiveTrue().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private Supplier findOrThrow(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fournisseur non trouvé avec l'ID: " + id));
    }

    private Supplier mapToEntity(SupplierRequest req, Supplier supplier) {
        supplier.setCode(req.getCode().trim().toUpperCase());
        supplier.setName(req.getName().trim());
        supplier.setAddress(req.getAddress());
        supplier.setPhone(req.getPhone());
        supplier.setFax(req.getFax());
        supplier.setEmail(req.getEmail());
        supplier.setContactPerson(req.getContactPerson());
        supplier.setIce(req.getIce());
        supplier.setRc(req.getRc());
        supplier.setNotes(req.getNotes());
        supplier.setActive(req.isActive());
        return supplier;
    }

    private SupplierResponse mapToResponse(Supplier s) {
        SupplierResponse r = new SupplierResponse();
        r.setId(s.getId());
        r.setCode(s.getCode());
        r.setName(s.getName());
        r.setAddress(s.getAddress());
        r.setPhone(s.getPhone());
        r.setFax(s.getFax());
        r.setEmail(s.getEmail());
        r.setContactPerson(s.getContactPerson());
        r.setIce(s.getIce());
        r.setRc(s.getRc());
        r.setNotes(s.getNotes());
        r.setActive(s.isActive());
        r.setProductCount(s.getProducts().size());
        r.setCreatedAt(s.getCreatedAt());
        r.setUpdatedAt(s.getUpdatedAt());
        return r;
    }
}
