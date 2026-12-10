package com.project.agriculturalblogapplication.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GuideGroup {
    VEGETABLE(GuideKind.PLANT), LEAFY_GREEN(GuideKind.PLANT), HERB(GuideKind.PLANT), ROOT_CROP(GuideKind.PLANT),
    CLIMBER(GuideKind.PLANT), FRUIT(GuideKind.PLANT), FLOWER(GuideKind.PLANT), ORNAMENTAL(GuideKind.PLANT), MICROGREEN(GuideKind.PLANT),
    SUNLIGHT_SPACE(GuideKind.SETUP), CONTAINER_SOIL(GuideKind.SETUP), SEASONAL_CARE(GuideKind.SETUP),
    LEAVES(GuideKind.PROBLEM), FLOWERING(GuideKind.PROBLEM), PESTS(GuideKind.PROBLEM), WEATHER(GuideKind.PROBLEM);

    private final GuideKind kind;
}
