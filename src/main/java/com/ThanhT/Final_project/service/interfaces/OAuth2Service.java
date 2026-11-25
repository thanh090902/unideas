package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.enums.OAuthProvider;

public interface OAuth2Service {

    // URL dieu huong trinh duyet toi trang dang nhap cua provider.
    String buildAuthorizeUrl(OAuthProvider provider, String state);

    // Doi authorization code (tu callback cua provider) lay thong tin nguoi dung that, tim-hoac-tao
    // UserEntity tuong ung, roi tra ve 1 ma trao doi 1 lan (KHONG phai JWT that) de redirect ve frontend.
    String completeLogin(OAuthProvider provider, String code);

    // Doi ma trao doi 1 lan lay cap JWT that (xem OAuth2Controller/OAuth2ServiceImpl).
    AuthResponse exchange(String code);
}
