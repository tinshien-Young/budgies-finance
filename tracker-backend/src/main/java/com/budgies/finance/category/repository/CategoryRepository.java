package com.budgies.finance.category.repository;

import com.budgies.finance.category.model.Category;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    @Override
    @EntityGraph(attributePaths = "parentCategory")
    Optional<Category> findById(UUID id);

    @EntityGraph(attributePaths = "parentCategory")
    List<Category> findByDefaultCategoryTrueOrUser_IdOrderByNameAsc(UUID userId);

    @EntityGraph(attributePaths = "parentCategory")
    List<Category> findByDefaultCategoryTrueOrderByNameAsc();

    @EntityGraph(attributePaths = "parentCategory")
    @Query("select c from Category c where c.id = :categoryId and (c.user is null or c.user.id = :userId)")
    Optional<Category> findAvailableById(@Param("categoryId") UUID categoryId, @Param("userId") UUID userId);

    @Query("select c from Category c where c.user is null or c.user.id = :userId order by c.type, c.name")
    List<Category> findAllAvailable(@Param("userId") UUID userId);

    boolean existsByUser_IdAndNameIgnoreCase(UUID userId, String name);

    boolean existsByUser_IdAndNameIgnoreCaseAndIdNot(UUID userId, String name, UUID categoryId);

    Optional<Category> findByDefaultCategoryTrueAndNameAndParentCategoryIsNull(String name);

    Optional<Category> findByDefaultCategoryTrueAndNameAndParentCategory_Id(String name, UUID parentCategoryId);

    List<Category> findByParentCategory_Id(UUID parentCategoryId);

    List<Category> findByDefaultCategoryFalse();
}
