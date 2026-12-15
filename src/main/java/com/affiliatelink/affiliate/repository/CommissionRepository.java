package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Commission;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommissionRepository extends JpaRepository<Commission, Long> {
}
