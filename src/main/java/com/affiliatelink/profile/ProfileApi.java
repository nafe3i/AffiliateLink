package com.affiliatelink.profile;

public interface ProfileApi {
    void requiredActiveAdvertiser(Long advertiserId);

    void requiredActivePublisher(Long publisherId);
}