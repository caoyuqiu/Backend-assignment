package com.yunshu.zhixue.module.publicapi.vo;

import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;

public record DimensionVO(
        String id,
        String code,
        String name,
        String description,
        String color,
        Integer sortOrder
) {
    public static DimensionVO from(AbilityDimension d) {
        return new DimensionVO(
                String.valueOf(d.getId()),
                d.getCode(),
                d.getName(),
                d.getDescription(),
                d.getColor(),
                d.getSortOrder()
        );
    }
}
