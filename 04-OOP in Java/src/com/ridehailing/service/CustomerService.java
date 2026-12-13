package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CustomerService {
    private final Map<String, Customer> customers = new LinkedHashMap<>();

    public Customer register(String name, String phone, Location location, String upiId) {
        return register(name, phone, location, upiId, Money.ZERO);
    }

    public Customer register(String name, String phone, Location location, String upiId, Money initialWallet) {
        Customer customer = new Customer(name, phone, location, upiId, initialWallet);
        customers.put(customer.getId(), customer);
        return customer;
    }

    public Customer findById(String id) {
        return customers.get(id);
    }

    public List<Customer> allCustomers() {
        return Collections.unmodifiableList(new ArrayList<>(customers.values()));
    }
}
