package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.response.CourtImageResponse;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    CourtImageResponse uploadCourtImage(Long courtId, MultipartFile file);

    void deleteCourtImage(Long courtId, Long imageId);
}
