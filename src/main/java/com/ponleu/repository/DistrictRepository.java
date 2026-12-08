package com.ponleu.repository;

import com.ponleu.entity.District;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictRepository extends JpaRepository<District, String> {

    List<District> findByProvinceCodeOrderByCode(String provinceCode);
}
