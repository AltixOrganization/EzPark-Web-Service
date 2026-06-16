package com.ezpark.web_service.parkings.application.internal.outboundservices.acl;

public interface ProfileContextFacade {
    boolean checkProfileExistById(Long profileId) throws Exception;
}
