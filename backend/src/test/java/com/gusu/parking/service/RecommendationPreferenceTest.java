package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationPreferenceTest {

    @ParameterizedTest
    @EnumSource(RecommendationService.Preference.class)
    void everyPreferenceWeightSetSumsToOne(RecommendationService.Preference preference) {
        double sum = preference.distanceWeight + preference.availabilityWeight + preference.priceWeight;
        assertThat(sum).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(preference.distanceWeight).isPositive();
        assertThat(preference.availabilityWeight).isPositive();
        assertThat(preference.priceWeight).isPositive();
        assertThat(preference.label).isNotBlank();
    }

    @Test
    void pricePreferenceWeightsPriceHighestAndDistancePreferenceWeightsDistanceHighest() {
        RecommendationService.Preference price = RecommendationService.Preference.PRICE;
        assertThat(price.priceWeight).isGreaterThan(price.availabilityWeight).isGreaterThan(price.distanceWeight);

        RecommendationService.Preference distance = RecommendationService.Preference.DISTANCE;
        assertThat(distance.distanceWeight).isGreaterThan(distance.priceWeight).isGreaterThan(distance.availabilityWeight);

        RecommendationService.Preference availability = RecommendationService.Preference.AVAILABILITY;
        assertThat(availability.availabilityWeight).isGreaterThan(availability.distanceWeight).isGreaterThan(availability.priceWeight);
    }

    @Test
    void missingPreferenceDefaultsToBalancedAndTextIsCaseInsensitive() {
        assertThat(RecommendationService.Preference.from(null)).isEqualTo(RecommendationService.Preference.BALANCED);
        assertThat(RecommendationService.Preference.from("   ")).isEqualTo(RecommendationService.Preference.BALANCED);
        assertThat(RecommendationService.Preference.from("price")).isEqualTo(RecommendationService.Preference.PRICE);
        assertThat(RecommendationService.Preference.from(" Availability ")).isEqualTo(RecommendationService.Preference.AVAILABILITY);
    }

    @Test
    void unsupportedPreferenceIsRejectedAsBadRequest() {
        assertThatThrownBy(() -> RecommendationService.Preference.from("CHEAPEST"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持的推荐偏好");
    }
}
