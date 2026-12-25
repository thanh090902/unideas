package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.enums.OAuthProvider;

public interface OAuth2Service {

    // URL that redirects the browser to the provider's login page.
    String buildAuthorizeUrl(OAuthProvider provider, String state);

    // Exchanges the authorization code (from the provider's callback) for the real user info, finds-or-
    // creates the matching UserEntity, then returns a one-time exchange code (NOT a real JWT) to redirect
    // back to the frontend.
    String completeLogin(OAuthProvider provider, String code);

    // Exchanges the one-time exchange code for the real JWT pair (see OAuth2Controller/OAuth2ServiceImpl).
    AuthResponse exchange(String code);
}
