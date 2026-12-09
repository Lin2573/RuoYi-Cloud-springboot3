package com.ruoyi.system.hotel.util;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 酒店模块日期/单号工具
 */
public class HotelUtils
{
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Date -> LocalDate（兼容 java.sql.Date / Timestamp） */
    public static LocalDate toLocalDate(Date date)
    {
        if (date == null)
        {
            return null;
        }
        if (date instanceof java.sql.Date)
        {
            return ((java.sql.Date) date).toLocalDate();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** LocalDate -> java.sql.Date（用于 SQL 的 date 参数） */
    public static java.sql.Date toSqlDate(LocalDate date)
    {
        return date == null ? null : java.sql.Date.valueOf(date);
    }

    /** Date -> yyyy-MM-dd 字符串 */
    public static String format(Date date)
    {
        LocalDate local = toLocalDate(date);
        return local == null ? null : local.format(DATE_FMT);
    }

    /** 相差天数（离店 - 入住） */
    public static int nights(Date checkIn, Date checkOut)
    {
        LocalDate in = toLocalDate(checkIn);
        LocalDate out = toLocalDate(checkOut);
        return (int) ChronoUnit.DAYS.between(in, out);
    }

    /** [start, end) 之间的日期列表 */
    public static List<LocalDate> dateRange(LocalDate start, LocalDate endExclusive)
    {
        List<LocalDate> list = new ArrayList<>();
        for (LocalDate d = start; d.isBefore(endExclusive); d = d.plusDays(1))
        {
            list.add(d);
        }
        return list;
    }

    /** 订单号：H + 时间戳 + 4位随机数 */
    public static String orderNo()
    {
        return "H" + System.currentTimeMillis() + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    /** 支付单号：P + 时间戳 + 4位随机数 */
    public static String payNo()
    {
        return "P" + System.currentTimeMillis() + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
