package com.ecommerce.service;

import com.ecommerce.exceptions.APIException;
import com.ecommerce.exceptions.ResourceNotFoundException;
import com.ecommerce.model.Address;
import com.ecommerce.model.User;
import com.ecommerce.payload.AddressDTO;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.UserRepository;
import com.ecommerce.util.AuthUtil;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AddressServiceImpl implements AddressService
{
    @Autowired
    private AuthUtil authUtil;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private UserRepository userRepository;

    @Override
    public AddressDTO createAddress(AddressDTO addressDTO)
    {
        User user = authUtil.loggedInUser();
        Address address = modelMapper.map(addressDTO, Address.class);

        user.getAddresses().add(address);
        address.setUser(user);

        Address savedAddress = addressRepository.save(address);
        return modelMapper.map(savedAddress, AddressDTO.class);
    }

    @Override
    public List<AddressDTO> getAllAddresses()
    {
        List<Address> addressList = addressRepository.findAll();
        if(addressList.isEmpty())
            throw new APIException("Address list is empty");

        List<AddressDTO> addressDTOList = addressList.stream()

        .map(address -> modelMapper.map(address, AddressDTO.class)).toList();
        return addressDTOList;
    }

    @Override
    public AddressDTO getAddressById(Long addressId)
    {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "address-id",  addressId));

        return modelMapper.map(address, AddressDTO.class);
    }

    @Override
    public List<AddressDTO> getAddressListByUser()
    {
        User user = authUtil.loggedInUser();
        List<Address> userAddressList = user.getAddresses();
        if(userAddressList.isEmpty()) throw new APIException("Address list is empty");
        return userAddressList.stream().map(item -> modelMapper.map(item, AddressDTO.class)).toList();
    }

    @Override
    public AddressDTO updateUserAddress(Long addressId, AddressDTO addressDTO)
    {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "address-id",  addressId));

        if(addressDTO.getStreet() != null) {
            address.setStreet(addressDTO.getStreet());
        }
        if(addressDTO.getBuildingName() != null) {
            address.setBuildingName(addressDTO.getBuildingName());
        }
        if(addressDTO.getCity() != null) {
            address.setCity(addressDTO.getCity());
        }
        if(addressDTO.getState() != null) {
            address.setState(addressDTO.getState());
        }
        if (addressDTO.getCountry() != null) {
            address.setCountry(addressDTO.getCountry());
        }
        if(addressDTO.getPincode() != null) {
            address.setPincode(addressDTO.getPincode());
        }

        Address updatedAddress = addressRepository.save(address);

        User user = address.getUser();
        user.getAddresses().removeIf(item -> item.getAddressId().equals(addressId));
        user.getAddresses().add(updatedAddress);
        userRepository.save(user);

        return modelMapper.map(updatedAddress, AddressDTO.class);
    }

    @Override
    public String deleteUserAddress(Long addressId)
    {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "address-id",  addressId));

        User user = address.getUser();
        user.getAddresses().removeIf(item -> item.getAddressId().equals(addressId));
        userRepository.save(user);

        addressRepository.delete(address);

        return "Address has been deleted";
    }
}
