package com.ebook.backend.user.exception;

import com.ebook.backend.common.exception.NotFoundException;

public class UserNotFoundException extends NotFoundException {
    public UserNotFoundException(String userId) {
        super("User", userId);
    }
}
