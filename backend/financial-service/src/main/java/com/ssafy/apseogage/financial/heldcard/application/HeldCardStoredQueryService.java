package com.ssafy.apseogage.financial.heldcard.application;

import com.ssafy.apseogage.financial.common.error.*;
import com.ssafy.apseogage.financial.common.web.InternalContext;
import com.ssafy.apseogage.financial.heldcard.presentation.HeldCardResponses.*;
import com.ssafy.apseogage.financial.integration.domain.HeldCardPort;
import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class HeldCardStoredQueryService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public HeldCardStoredQueryService(JdbcTemplate jdbc,ObjectMapper mapper) { this.jdbc=jdbc;this.mapper=mapper; }
    private long source(InternalContext c,String id,int page,int size) {
        if(page<0 || size<1 || size>100) throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        var rows=jdbc.query("select d.data_source_id from financial.data_source d join financial.held_card_link l using(data_source_id) where d.business_id=? and d.public_id=? and d.store_id=? and d.source_type='HELD_CARD'",(rs,n)->rs.getLong(1),c.businessId(),id,c.storeId());
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.DATA_SOURCE_NOT_FOUND);
        return rows.getFirst();
    }
    public Page<Transaction> transactions(InternalContext c,String id,LocalDate from,LocalDate to,int page,int size) {
        if(from!=null && to!=null && from.isAfter(to)) throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        long source=source(c,id,page,size);
        String filter=" where data_source_id=? and (cast(? as date) is null or transaction_date>=?) and (cast(? as date) is null or transaction_date<=?)";
        long total=jdbc.queryForObject("select count(*) from financial.held_card_transaction"+filter,Long.class,source,from,from,to,to);
        var items=jdbc.query("select projection from financial.held_card_transaction"+filter+" order by transaction_date desc,transaction_time desc,provider_transaction_id asc limit ? offset ?",(rs,n)->{
            var r=mapper.readValue(rs.getString(1),HeldCardPort.Transaction.class);
            return new Transaction(r.providerTransactionId(),r.date(),r.time(),r.merchantName(),r.categoryName(),r.amount(),r.status(),r.billed(),r.paymentStatus());
        },source,from,from,to,to,size,(long)page*size);
        return new Page<>(id,items,page,size,total);
    }
    public Page<Bill> bills(InternalContext c,String id,YearMonth from,YearMonth to,int page,int size) {
        if(from!=null && to!=null && from.isAfter(to)) throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        long source=source(c,id,page,size);String a=from==null?null:from.toString(),b=to==null?null:to.toString();
        String filter=" where data_source_id=? and (cast(? as varchar) is null or billing_month>=?) and (cast(? as varchar) is null or billing_month<=?)";
        long total=jdbc.queryForObject("select count(*) from financial.held_card_bill"+filter,Long.class,source,a,a,b,b);
        var items=jdbc.query("select projection from financial.held_card_bill"+filter+" order by billing_month desc,billing_week desc limit ? offset ?",(rs,n)->mapper.readValue(rs.getString(1),Bill.class),source,a,a,b,b,size,(long)page*size);
        return new Page<>(id,items,page,size,total);
    }
}
