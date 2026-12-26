package com.najda.patient.service;

import com.najda.patient.dto.UserCreateRequest;
import com.najda.patient.dto.UserResponse;
import com.najda.patient.dto.UserUpdateRequest;
import com.najda.patient.entity.Role;
import com.najda.patient.entity.User;
import com.najda.patient.exception.ConflictException;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.PatientRepository;
import com.najda.patient.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       PatientRepository patientRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(UserCreateRequest request) {
        String email = normaliser(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Un compte existe déjà avec l'email " + email);
        }
        User user = new User(email, passwordEncoder.encode(request.motDePasse()), request.role());
        // id null -> JPA fait un INSERT et MySQL fournit l'id (AUTO_INCREMENT)
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll(Role role) {
        List<User> users = (role == null) ? userRepository.findAll() : userRepository.findByRole(role);
        return users.stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(getUserOrThrow(id));
    }

    public UserResponse update(Long id, UserUpdateRequest request) {
        User user = getUserOrThrow(id);
        String email = normaliser(request.email());

        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new ConflictException("Un autre compte utilise déjà l'email " + email);
        }
        // Un compte qui a une fiche patient doit rester PATIENT.
        if (request.role() != Role.PATIENT && patientRepository.existsById(id)) {
            throw new ConflictException("Le compte " + id
                    + " a une fiche patient : supprimez-la avant de changer le rôle");
        }

        user.setEmail(email);
        user.setRole(request.role());
        if (request.motDePasse() != null) {
            user.setMotDePasse(passwordEncoder.encode(request.motDePasse()));
        }
        return UserResponse.from(user);
    }

    public void delete(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("Aucun utilisateur avec l'id " + id);
        }
        // Sinon la fiche patient garderait un id qui ne correspond plus à aucun compte.
        if (patientRepository.existsById(id)) {
            throw new ConflictException("Le compte " + id
                    + " a une fiche patient : supprimez d'abord DELETE /api/patients/" + id);
        }
        userRepository.deleteById(id);
    }

    private User getUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun utilisateur avec l'id " + id));
    }

    private String normaliser(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
