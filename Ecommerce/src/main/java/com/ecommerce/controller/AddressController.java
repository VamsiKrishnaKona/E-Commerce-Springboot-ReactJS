package com.ecommerce.controller;

import com.ecommerce.payload.AddressDTO;
import com.ecommerce.service.AddressService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AddressController
{
    @Autowired
    private AddressService addressService;

    @PostMapping("/addresses")
    public ResponseEntity<?> createAddress(@Valid @RequestBody AddressDTO addressDTO)
    {
        AddressDTO addressCreated = addressService.createAddress(addressDTO);
        return new ResponseEntity<>(addressCreated, HttpStatus.CREATED);
    }

    @GetMapping("/admin/addresses")
    public ResponseEntity<?> getAllAddresses()
    {
        List<AddressDTO> UsersAddressList = addressService.getAllAddresses();
        return new ResponseEntity<>(UsersAddressList, HttpStatus.FOUND);
    }

    @GetMapping("/admin/addresses/{addressId}")
    public ResponseEntity<?> getAllAddresses(@PathVariable Long addressId)
    {
        AddressDTO address = addressService.getAddressById(addressId);
        return new ResponseEntity<>(address, HttpStatus.FOUND);
    }

    @GetMapping("/addresses")
    public ResponseEntity<?> getUserAddressList()
    {
        List<AddressDTO> UserAddressList = addressService.getAddressListByUser();
        return new ResponseEntity<>(UserAddressList, HttpStatus.FOUND);
    }

    @PutMapping("/addresses/{addressId}")
    public ResponseEntity<?> updateAddress(@PathVariable Long addressId, @RequestBody AddressDTO addressDTO)
    {
        AddressDTO updatedAddress = addressService.updateUserAddress(addressId, addressDTO);
        return new ResponseEntity<>(updatedAddress, HttpStatus.FOUND);
    }

    @DeleteMapping("/addresses/{addressId}")
    public ResponseEntity<?> deleteAddress(@PathVariable Long addressId)
    {
        String response = addressService.deleteUserAddress(addressId);
        return new ResponseEntity<>(response, HttpStatus.FOUND);
    }
}
