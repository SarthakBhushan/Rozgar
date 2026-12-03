package com.rozgar.backend.business.service;


import com.rozgar.backend.auth.entity.User;
import com.rozgar.backend.business.dto.request.CreateBusinessRequest;
import com.rozgar.backend.business.dto.request.UpdateBusinessRequest;
import com.rozgar.backend.business.dto.response.BusinessResponse;
import com.rozgar.backend.business.entity.Business;
import com.rozgar.backend.business.enums.BusinessStatus;
import com.rozgar.backend.business.enums.BusinessType;
import com.rozgar.backend.business.repository.BusinessRepository;
import com.rozgar.backend.common.exception.ConflictException;
import com.rozgar.backend.common.exception.ForbiddenException;
import com.rozgar.backend.common.exception.ResourceNotFoundException;
import com.rozgar.backend.common.response.PagedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BusinessService {

    private final BusinessRepository businessRepository;

    @Transactional
    public BusinessResponse create(CreateBusinessRequest request, User currentUser){

        if(businessRepository.existsByOwnerId(currentUser.getId())){
            throw new ConflictException("You already have a registered business");
        }

        String gst = (request.gstNumber() != null && !request.gstNumber().isBlank()) ? request.gstNumber() : null;
        String pan = (request.panNumber() != null && !request.panNumber().isBlank()) ? request.panNumber() : null;
        String website = (request.website() != null && !request.website().isBlank()) ? request.website() : null;

        if(gst != null && businessRepository.existsByGstNumber(gst)){
            throw new ConflictException("A business with this GST number already exists");
        }

        if(pan != null && businessRepository.existsByPanNumber(pan)){
            throw new ConflictException("A business with this PAN number already exists");
        }

        Business business = Business.builder()
                .name(request.name())
                .description(request.description())
                .businessType(request.businessType())
                .gstNumber(gst)
                .panNumber(pan)
                .city(request.city())
                .state(request.state())
                .pincode(request.pincode())
                .address(request.address())
                .phone(request.phone())
                .website(website)
                .bankAccountNumber(request.bankAccountNumber())
                .ifscCode(request.ifscCode())
                .accountHolderName(request.accountHolderName())
                .bankName(request.bankName())
                .ownerId(currentUser.getId())
                .status(BusinessStatus.PENDING)
                .build();

        return BusinessResponse.from(businessRepository.save(business));
    }

    @Transactional(readOnly = true)
    public BusinessResponse getById(Long id){
        return BusinessResponse.publicView(findById(id));
    }

    @Transactional(readOnly = true)
    public BusinessResponse getMyBusiness(User currentUser){
        Business business = businessRepository.findByOwnerId(currentUser.getId())
                .orElseThrow(()-> new ResourceNotFoundException(
                        "You do not have a registered business yet"
                ));
        return BusinessResponse.from(business);
    }

    @Transactional
    public BusinessResponse update(Long id, UpdateBusinessRequest request, User currentUser){
        Business business = findById(id);
        if(!business.getOwnerId().equals(currentUser.getId())){
            throw new ForbiddenException("You are not the owner of this business");
        }
        if(request.name() !=null)business.setName(request.name());
        if(request.description() !=null)business.setDescription(request.description());
        if (request.businessType() != null) business.setBusinessType(request.businessType());
        if (request.city()         != null) business.setCity(request.city());
        if (request.state()        != null) business.setState(request.state());
        if (request.pincode()      != null) business.setPincode(request.pincode());
        if (request.address()      != null) business.setAddress(request.address());
        if (request.phone()        != null) business.setPhone(request.phone());
        if (request.website()      != null) business.setWebsite(request.website());
        if (request.bankAccountNumber() != null && !request.bankAccountNumber().isBlank()) business.setBankAccountNumber(request.bankAccountNumber());
        if (request.ifscCode()          != null && !request.ifscCode().isBlank()) business.setIfscCode(request.ifscCode());
        if (request.accountHolderName() != null && !request.accountHolderName().isBlank()) business.setAccountHolderName(request.accountHolderName());
        if (request.bankName()          != null && !request.bankName().isBlank()) business.setBankName(request.bankName());
        return BusinessResponse.from(businessRepository.save(business));
    }

    @Transactional
    public void delete(Long id, User currentUser){
        Business business = findById(id);
        if(!business.getOwnerId().equals(currentUser.getId())){
            throw new ForbiddenException("You are not the owner of this business");
        }
        businessRepository.delete(business);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BusinessResponse> browse(
            String city, BusinessType type, int page, int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        Page<BusinessResponse> businesses = businessRepository
                .searchBusinesses(BusinessStatus.VERIFIED, type, city, pageable)
                .map(BusinessResponse::publicView);

        return PagedResponse.from(businesses);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BusinessResponse> listByStatus(BusinessStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<BusinessResponse> businesses = businessRepository
                .findByStatus(status, pageable)
                .map(BusinessResponse::from);
        return PagedResponse.from(businesses);
    }

    @Transactional
    public BusinessResponse updateStatus(Long id, BusinessStatus status) {
        Business business = findById(id);
        business.setStatus(status);
        return BusinessResponse.from(businessRepository.save(business));
    }

    private Business findById(Long id){
        return businessRepository.findById(id)
                .orElseThrow(()-> new ResourceNotFoundException("Business", String.valueOf(id)));
    }
}
