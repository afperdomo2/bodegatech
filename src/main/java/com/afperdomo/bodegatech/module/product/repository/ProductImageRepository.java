package com.afperdomo.bodegatech.module.product.repository;

import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductImageRepository extends JpaRepository<ProductImage, UUID> {

    List<ProductImage> findByProductIdOrderByCreatedAtAsc(UUID productId);

    List<ProductImage> findByProductIdAndStatusOrderByCreatedAtAsc(UUID productId, ImageStatus status);

    boolean existsByProductIdAndFileKey(UUID productId, String fileKey);

    /**
     * Devuelve las imágenes del producto cuyo {@code fileKey} está en la lista dada.
     * Se usa al confirmar varias subidas para validar duplicados en una sola consulta.
     */
    List<ProductImage> findByProductIdAndFileKeyIn(UUID productId, Collection<String> fileKeys);

    Optional<ProductImage> findByIdAndProductId(UUID imageId, UUID productId);

    /**
     * Cuenta las imágenes en un estado concreto.
     *
     * @param status estado a contar
     * @return número de imágenes en ese estado
     */
    long countByStatus(ImageStatus status);

    /**
     * Establece isMain=false para todas las imágenes del producto excepto la especificada.
     * Usado al cambiar la imagen principal para asegurar solo una imagen sea marcada como principal.
     */
    @Modifying
    @Transactional
    @Query("UPDATE ProductImage pi SET pi.isMain = false " +
           "WHERE pi.product.id = :productId AND pi.id != :imageId")
    void setAllImagesNotMain(@Param("productId") UUID productId, @Param("imageId") UUID imageId);
}
