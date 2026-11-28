package com.ecommerce.service;

import com.ecommerce.payload.AddressDTO;
import jakarta.validation.Valid;

import java.util.List;

public interface AddressService {
    AddressDTO createAddress(@Valid AddressDTO addressDTO);

    List<AddressDTO> getAllAddresses();

    AddressDTO getAddressById(Long addressId);

    List<AddressDTO> getAddressListByUser();

    AddressDTO updateUserAddress(Long addressId, AddressDTO addressDTO);

    String deleteUserAddress(Long addressId);
}
