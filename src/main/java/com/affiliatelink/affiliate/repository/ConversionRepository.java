package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Conversion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConversionRepository extends JpaRepository<Conversion, Long> {

    Optional<Conversion> findByAdvertiserIdAndOrderNumber(Long advertiserId, String orderNumber);
}
