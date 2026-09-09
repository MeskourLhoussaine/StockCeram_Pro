package com.stockceram.ui.util;

import com.stockceram.entity.User;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.springframework.stereotype.Component;

@Component
public class SessionManager {

    private static final ObjectProperty<User> currentUser = new SimpleObjectProperty<>();
    private static String authToken = null;

    public static User getCurrentUser() {
        return currentUser.get();
    }

    public static void setCurrentUser(User user) {
        currentUser.set(user);
    }

    public static ObjectProperty<User> currentUserProperty() {
        return currentUser;
    }

    public static String getAuthToken() {
        return authToken;
    }

    public static void setAuthToken(String token) {
        authToken = token;
    }

    public static boolean isAdmin() {
        User user = getCurrentUser();
        return user != null && user.getRole() == User.Role.ADMIN;
    }

    public static Long getCurrentUserId() {
        User user = getCurrentUser();
        return user != null ? user.getId() : null;
    }

    public static void clearSession() {
        currentUser.set(null);
        authToken = null;
    }
}
