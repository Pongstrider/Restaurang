package se.storgatan.schema.data.remote;

import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.NotFoundException;
import se.storgatan.schema.domain.ServerException;
import se.storgatan.schema.domain.ShiftConflictException;
import se.storgatan.schema.domain.UnauthorizedException;

final class ApiCallHelper {
    private ApiCallHelper() {}

    static AppException mapError(int code) {
        switch (code) {
            case 401: return new UnauthorizedException();
            case 404: return new NotFoundException();
            case 409: return new ShiftConflictException();
            default: return new ServerException(code);
        }
    }
}
