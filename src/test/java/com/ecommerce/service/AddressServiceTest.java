package com.ecommerce.service;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.AddressMapperImpl;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.service.impl.AddressServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock
    private AddressRepository addressRepository;
    @Mock
    private OrderRepository orderRepository;

    private AddressService addressService;

    private final User owner = user(1L, Role.CUSTOMER);
    private final User stranger = user(2L, Role.CUSTOMER);
    private final User admin = user(3L, Role.ADMIN);

    private final AddressRequest request =
            new AddressRequest("New Street", "New Building", "Mumbai", "Maharashtra", "India", "400001", null, null);

    @BeforeEach
    void setUp() {
        addressService = new AddressServiceImpl(addressRepository, new AddressMapperImpl(), orderRepository);
    }

    @Test
    void createAddressAssignsTheUserAndSaves() {
        when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> {
            Address saved = invocation.getArgument(0);
            saved.setAddressId(10L);
            return saved;
        });

        AddressResponse response = addressService.createAddress(request, owner);

        ArgumentCaptor<Address> saved = ArgumentCaptor.forClass(Address.class);
        verify(addressRepository).save(saved.capture());
        assertThat(saved.getValue().getUser()).isSameAs(owner);
        assertThat(response).isEqualTo(new AddressResponse(
                10L, "New Street", "New Building", "Mumbai", "Maharashtra", "India", "400001", null, null));
    }

    @Test
    void createAddressKeepsTheCoordinates() {
        when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AddressResponse response = addressService.createAddress(new AddressRequest(
                "New Street", "New Building", "Mumbai", "Maharashtra", "India", "400001", 19.076, 72.8777), owner);

        assertThat(response.latitude()).isEqualTo(19.076);
        assertThat(response.longitude()).isEqualTo(72.8777);
    }

    @Test
    void getAddressesReturnsEveryAddress() {
        when(addressRepository.findAll()).thenReturn(List.of(address(10L, owner), address(11L, stranger)));

        assertThat(addressService.getAddresses())
                .extracting(AddressResponse::addressId)
                .containsExactly(10L, 11L);
    }

    @Test
    void getUserAddressesReturnsOnlyWhatTheRepositoryFindsForTheUser() {
        when(addressRepository.findByUser(owner)).thenReturn(List.of(address(10L, owner)));

        assertThat(addressService.getUserAddresses(owner))
                .extracting(AddressResponse::addressId)
                .containsExactly(10L);
    }

    @Test
    void getAddressByIdAllowsTheOwner() {
        when(addressRepository.findById(10L)).thenReturn(Optional.of(address(10L, owner)));

        assertThat(addressService.getAddressById(10L, owner).addressId()).isEqualTo(10L);
    }

    @Test
    void getAddressByIdAllowsAnAdmin() {
        when(addressRepository.findById(10L)).thenReturn(Optional.of(address(10L, owner)));

        assertThat(addressService.getAddressById(10L, admin).addressId()).isEqualTo(10L);
    }

    @Test
    void getAddressByIdRejectsAnotherUser() {
        when(addressRepository.findById(10L)).thenReturn(Optional.of(address(10L, owner)));

        assertThatThrownBy(() -> addressService.getAddressById(10L, stranger))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessage("You are not allowed to view address with id: 10");
    }

    @Test
    void getAddressByIdFailsWhenTheAddressDoesNotExist() {
        when(addressRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.getAddressById(99L, owner))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Address not found with addressId: 99");
    }

    @Test
    void updateAddressChangesTheFieldsButKeepsIdAndOwner() {
        Address existing = address(10L, owner);
        when(addressRepository.findById(10L)).thenReturn(Optional.of(existing));

        AddressResponse response = addressService.updateAddress(10L, request, admin);

        assertThat(response.street()).isEqualTo("New Street");
        assertThat(response.city()).isEqualTo("Mumbai");
        assertThat(existing.getStreet()).isEqualTo("New Street");
        assertThat(existing.getAddressId()).isEqualTo(10L);
        assertThat(existing.getUser()).isSameAs(owner);
    }

    @Test
    void updateAddressRejectsAnotherUserAndChangesNothing() {
        Address existing = address(10L, owner);
        when(addressRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> addressService.updateAddress(10L, request, stranger))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(existing.getStreet()).isEqualTo("Old Street");
    }

    @Test
    void deleteAddressDeletesForTheOwner() {
        Address existing = address(10L, owner);
        when(addressRepository.findById(10L)).thenReturn(Optional.of(existing));

        String message = addressService.deleteAddress(10L, owner);

        verify(addressRepository).delete(existing);
        assertThat(message).isEqualTo("Address deleted successfully with addressId: 10");
    }

    @Test
    void deleteAddressRejectsAnotherUser() {
        when(addressRepository.findById(10L)).thenReturn(Optional.of(address(10L, owner)));

        assertThatThrownBy(() -> addressService.deleteAddress(10L, stranger))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(addressRepository, never()).delete(any(Address.class));
    }

    @Test
    void anAddressUsedByAnOrderCannotBeDeleted() {
        Address existing = address(10L, owner);
        when(addressRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(orderRepository.existsByAddress(existing)).thenReturn(true);

        assertThatThrownBy(() -> addressService.deleteAddress(10L, owner))
                .isInstanceOf(ResourceInUseException.class);
        verify(addressRepository, never()).delete(any(Address.class));
    }

    private static User user(Long id, Role role) {
        User user = new User("user" + id, "user" + id + "@example.com", "encoded");
        user.setUserId(id);
        user.getRoles().add(role);
        return user;
    }

    private static Address address(Long id, User user) {
        Address address = new Address("Old Street", "Old Building", "Kolkata", "West Bengal", "India", "700001");
        address.setAddressId(id);
        address.setUser(user);
        return address;
    }
}
