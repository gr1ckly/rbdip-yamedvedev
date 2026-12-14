package com.rbdip.bookstore.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    // Resolve the SQL function only after any concurrent contract migration completes.
    @Modifying
    @Query(value = "LOCK TABLE customers IN ROW EXCLUSIVE MODE", nativeQuery = true)
    void lockForWrite();

    @Query(value = "SELECT find_or_create_customer(:fullName, :address, :phone)", nativeQuery = true)
    long findOrCreateId(String fullName, String address, String phone);
}
