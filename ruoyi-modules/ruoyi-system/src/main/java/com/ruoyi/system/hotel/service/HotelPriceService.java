package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;
import com.ruoyi.system.hotel.domain.HotelPricePolicy;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.domain.vo.PriceCalendarVo;
import com.ruoyi.system.hotel.mapper.HotelPriceCalendarMapper;
import com.ruoyi.system.hotel.mapper.HotelPricePolicyMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomTypeMapper;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 房价日历 + 动态房价策略
 */
@Service
public class HotelPriceService
{
    @Autowired
    private HotelPriceCalendarMapper priceMapper;

    @Autowired
    private HotelPricePolicyMapper policyMapper;

    @Autowired
    private HotelRoomTypeMapper roomTypeMapper;

    /** 房型房价日历（含每日价格） */
    public PriceCalendarVo selectCalendar(Long typeId, Date startDate, Date endDate)
    {
        HotelRoomType type = roomTypeMapper.selectRoomTypeById(typeId);
        if (type == null)
        {
            throw new ServiceException("房型不存在");
        }
        PriceCalendarVo vo = new PriceCalendarVo();
        vo.setTypeId(typeId);
        vo.setTypeName(type.getTypeName());
        vo.setBasePrice(type.getBasePrice());
        vo.setPrices(priceMapper.selectPriceList(typeId, startDate, endDate));
        return vo;
    }

    /** 生成/重算某房型一段时间的房价（手工价不覆盖） */
    @Transactional(rollbackFor = Exception.class)
    public int generate(Long typeId, Date startDate, Date endDate)
    {
        HotelRoomType type = roomTypeMapper.selectRoomTypeById(typeId);
        if (type == null)
        {
            throw new ServiceException("房型不存在");
        }
        LocalDate start = HotelUtils.toLocalDate(startDate);
        LocalDate end = HotelUtils.toLocalDate(endDate);
        if (start == null || end == null || end.isBefore(start))
        {
            throw new ServiceException("日期范围不正确");
        }
        int count = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1))
        {
            java.sql.Date sqlDate = HotelUtils.toSqlDate(date);
            HotelPriceCalendar exist = priceMapper.selectPrice(typeId, sqlDate);
            if (exist != null && "2".equals(exist.getSource()))
            {
                // 手工定价，跳过
                continue;
            }
            HotelPricePolicy policy = matchPolicy(typeId, date);
            BigDecimal price = calcPrice(type.getBasePrice(), policy);
            HotelPriceCalendar calendar = new HotelPriceCalendar();
            calendar.setTypeId(typeId);
            calendar.setPriceDate(sqlDate);
            calendar.setPrice(price);
            calendar.setSource(policy == null ? "0" : "1");
            priceMapper.savePrice(calendar);
            count++;
        }
        return count;
    }

    /** 手工设置某天房价 */
    public int setPrice(Long typeId, Date priceDate, BigDecimal price)
    {
        if (typeId == null || priceDate == null || price == null || price.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("房型、日期、价格不能为空且价格必须大于0");
        }
        HotelPriceCalendar calendar = new HotelPriceCalendar();
        calendar.setTypeId(typeId);
        calendar.setPriceDate(HotelUtils.toSqlDate(HotelUtils.toLocalDate(priceDate)));
        calendar.setPrice(price);
        calendar.setSource("2");
        return priceMapper.savePrice(calendar);
    }

    /** 某天房价：日历价 → 基准价 → 策略 */
    public BigDecimal priceOf(Long typeId, LocalDate date)
    {
        HotelPriceCalendar calendar = priceMapper.selectPrice(typeId, HotelUtils.toSqlDate(date));
        if (calendar != null && calendar.getPrice() != null)
        {
            return calendar.getPrice();
        }
        HotelRoomType type = roomTypeMapper.selectRoomTypeById(typeId);
        if (type == null || type.getBasePrice() == null)
        {
            throw new ServiceException("房型价格未配置");
        }
        return calcPrice(type.getBasePrice(), matchPolicy(typeId, date));
    }

    /** 计算 [checkIn, checkOut) 每晚房费合计（单间） */
    public BigDecimal sumPrice(Long typeId, Date checkIn, Date checkOut)
    {
        LocalDate in = HotelUtils.toLocalDate(checkIn);
        LocalDate out = HotelUtils.toLocalDate(checkOut);
        if (in == null || out == null || !out.isAfter(in))
        {
            throw new ServiceException("离店日期必须晚于入住日期");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate date : HotelUtils.dateRange(in, out))
        {
            total = total.add(priceOf(typeId, date));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** 每日价格列表（住客选日期时展示） */
    public List<HotelPriceCalendar> dailyPrices(Long typeId, Date checkIn, Date checkOut)
    {
        List<HotelPriceCalendar> result = new ArrayList<>();
        LocalDate in = HotelUtils.toLocalDate(checkIn);
        LocalDate out = HotelUtils.toLocalDate(checkOut);
        if (in == null || out == null || !out.isAfter(in))
        {
            return result;
        }
        for (LocalDate date = in; date.isBefore(out); date = date.plusDays(1))
        {
            HotelPriceCalendar item = new HotelPriceCalendar();
            item.setTypeId(typeId);
            item.setPriceDate(HotelUtils.toSqlDate(date));
            item.setPrice(priceOf(typeId, date));
            result.add(item);
        }
        return result;
    }

    private BigDecimal calcPrice(BigDecimal basePrice, HotelPricePolicy policy)
    {
        BigDecimal price = basePrice;
        if (policy != null && policy.getAdjustValue() != null)
        {
            if ("1".equals(policy.getAdjustType()))
            {
                // 按比例：0.2 表示上浮20%
                price = basePrice.multiply(BigDecimal.ONE.add(policy.getAdjustValue()));
            }
            else
            {
                // 按金额：-50 表示减50元
                price = basePrice.add(policy.getAdjustValue());
            }
        }
        if (price.compareTo(BigDecimal.ZERO) < 0)
        {
            price = BigDecimal.ZERO;
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    /** 匹配优先级最高的策略 */
    private HotelPricePolicy matchPolicy(Long typeId, LocalDate date)
    {
        List<HotelPricePolicy> policies = policyMapper.selectEnabledPolicies();
        for (HotelPricePolicy policy : policies)
        {
            if (policy.getTypeId() != null && !policy.getTypeId().equals(typeId))
            {
                continue;
            }
            LocalDate start = HotelUtils.toLocalDate(policy.getStartDate());
            LocalDate end = HotelUtils.toLocalDate(policy.getEndDate());
            if (start != null && date.isBefore(start))
            {
                continue;
            }
            if (end != null && date.isAfter(end))
            {
                continue;
            }
            int dayOfWeek = date.getDayOfWeek().getValue();
            String weekDays = StringUtils.isBlank(policy.getWeekDays()) ? "1,2,3,4,5,6,7" : policy.getWeekDays();
            if (!weekDays.contains(String.valueOf(dayOfWeek)))
            {
                continue;
            }
            return policy;
        }
        return null;
    }

    // ---------------- 房价策略管理 ----------------

    public List<HotelPricePolicy> selectPolicyList(HotelPricePolicy query)
    {
        return policyMapper.selectPolicyList(query);
    }

    public HotelPricePolicy selectPolicyById(Long policyId)
    {
        return policyMapper.selectPolicyById(policyId);
    }

    public int insertPolicy(HotelPricePolicy policy)
    {
        validatePolicy(policy);
        return policyMapper.insertPolicy(policy);
    }

    public int updatePolicy(HotelPricePolicy policy)
    {
        validatePolicy(policy);
        return policyMapper.updatePolicy(policy);
    }

    public int deletePolicies(Long[] policyIds)
    {
        return policyMapper.deletePolicyByIds(policyIds);
    }

    private void validatePolicy(HotelPricePolicy policy)
    {
        if (StringUtils.isBlank(policy.getPolicyName()) || policy.getStartDate() == null || policy.getEndDate() == null)
        {
            throw new ServiceException("策略名称、开始日期、结束日期不能为空");
        }
        if (HotelUtils.toLocalDate(policy.getEndDate()).isBefore(HotelUtils.toLocalDate(policy.getStartDate())))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
    }
}
