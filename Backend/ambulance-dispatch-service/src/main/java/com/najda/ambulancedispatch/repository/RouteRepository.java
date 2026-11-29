package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.Route;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RouteRepository extends JpaRepository<Route, Long> {

    List<Route> findByDispatchIdOrderByIdAsc(Long dispatchId);
}
