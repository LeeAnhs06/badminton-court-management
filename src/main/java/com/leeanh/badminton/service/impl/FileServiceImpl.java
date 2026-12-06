package com.leeanh.badminton.service.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.leeanh.badminton.dto.response.CourtImageResponse;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.CourtImage;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.CloudStorageException;
import com.leeanh.badminton.exception.NotFoundException;
import com.leeanh.badminton.repository.CourtImageRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );

    private final ObjectProvider<Cloudinary> cloudinaryProvider;
    private final CourtRepository courtRepository;
    private final CourtImageRepository courtImageRepository;

    @Override
    @Transactional
    public CourtImageResponse uploadCourtImage(Long courtId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Image file is required");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Only JPEG, PNG, and WebP images are supported");
        }

        Court court = courtRepository.findById(courtId)
                .orElseThrow(() -> new NotFoundException("Court not found"));

        Cloudinary cloudinary = cloudinaryProvider.getIfAvailable();
        if (cloudinary == null) {
            throw new CloudStorageException("Cloud storage service is not configured. Enable Cloudinary to upload images.");
        }

        try {
            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap("folder", "badminton-booking/courts/" + courtId)
            );
            String imageUrl = (String) uploadResult.get("secure_url");
            String publicId = (String) uploadResult.get("public_id");

            CourtImage saved = courtImageRepository.save(CourtImage.builder()
                    .court(court)
                    .imageUrl(imageUrl)
                    .publicId(publicId)
                    .build());

            return CourtImageResponse.builder()
                    .id(saved.getId())
                    .imageUrl(saved.getImageUrl())
                    .build();
        } catch (IOException e) {
            throw new CloudStorageException("Cloud storage service is temporarily unavailable", e);
        }
    }

    @Override
    @Transactional
    public void deleteCourtImage(Long courtId, Long imageId) {
        CourtImage image = courtImageRepository.findByIdAndCourtId(imageId, courtId)
                .orElseThrow(() -> new NotFoundException("Court image not found"));

        Cloudinary cloudinary = cloudinaryProvider.getIfAvailable();
        if (cloudinary != null && image.getPublicId() != null && !image.getPublicId().isBlank()) {
            try {
                cloudinary.uploader().destroy(image.getPublicId(), ObjectUtils.emptyMap());
            } catch (IOException e) {
                throw new CloudStorageException("Failed to remove image from cloud storage", e);
            }
        }

        courtImageRepository.delete(image);
    }
}
