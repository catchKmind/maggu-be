package com.maggu.maggu.map.client;

import lombok.Builder;

import java.util.List;

@Builder
public record AreaSpotResult(
        List<TourSpotItem> items,

        boolean complete
) {
}
