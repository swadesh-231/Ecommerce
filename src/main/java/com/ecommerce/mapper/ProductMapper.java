package com.ecommerce.mapper;

import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.Product;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ProductMapper {

    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "image", ignore = true)
    @Mapping(target = "imageFileId", ignore = true)
    @Mapping(target = "specialPrice", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "cartItems", ignore = true)
    Product toEntity(ProductRequest request);

    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "image", ignore = true)
    @Mapping(target = "imageFileId", ignore = true)
    @Mapping(target = "specialPrice", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "cartItems", ignore = true)
    void updateEntity(ProductRequest request, @MappingTarget Product product);

    ProductResponse toResponse(Product product);
}
