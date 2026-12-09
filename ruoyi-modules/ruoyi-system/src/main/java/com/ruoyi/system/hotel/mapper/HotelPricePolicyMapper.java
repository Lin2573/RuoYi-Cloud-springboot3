package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelPricePolicy;

/**
 * 房价策略 Mapper
 */
public interface HotelPricePolicyMapper
{
    List<HotelPricePolicy> selectPolicyList(HotelPricePolicy policy);

    HotelPricePolicy selectPolicyById(Long policyId);

    List<HotelPricePolicy> selectEnabledPolicies();

    int insertPolicy(HotelPricePolicy policy);

    int updatePolicy(HotelPricePolicy policy);

    int deletePolicyByIds(Long[] policyIds);
}
