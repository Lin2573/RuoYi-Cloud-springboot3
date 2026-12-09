package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelStayRequest;

/**
 * 住客续住/退房申请 Mapper
 */
public interface HotelStayRequestMapper
{
    int insertRequest(HotelStayRequest request);

    HotelStayRequest selectRequestById(Long requestId);

    HotelStayRequest selectRequestByPayNo(String payNo);

    int updateRequest(HotelStayRequest request);

    List<HotelStayRequest> selectRequestList(HotelStayRequest query);

    List<HotelStayRequest> selectByUserId(Long userId);

    List<HotelStayRequest> selectByCheckinId(Long checkinId);
}
