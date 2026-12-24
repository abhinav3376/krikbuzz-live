package com.krikbuzz.live.prediction.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class PredictionBucketConverter
        implements AttributeConverter<PredictionBucket, String> {

    @Override
    public String convertToDatabaseColumn(
            PredictionBucket bucket) {

        return bucket == null
                ? null
                : bucket.getValue();
    }

    @Override
    public PredictionBucket convertToEntityAttribute(
            String value) {

        return value == null
                ? null
                : PredictionBucket.fromValue(value);
    }
}