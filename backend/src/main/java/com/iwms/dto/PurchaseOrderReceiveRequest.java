package com.iwms.dto;

import lombok.Data;
import java.util.List;

@Data
public class PurchaseOrderReceiveRequest {
    private List<OrderItemRequest> items;
}
