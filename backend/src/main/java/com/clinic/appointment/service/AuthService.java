package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.dto.AuthDtos.LoginResult;
import com.clinic.appointment.dto.AuthDtos.Profile;
import com.clinic.appointment.dto.AuthDtos.RegisterRequest;
import com.clinic.appointment.dto.Requests.ProfileUpdate;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.security.AuthUser;
import com.clinic.appointment.security.JwtService;
import com.clinic.appointment.security.SecurityUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登录注册骨架。业务模块不要把鉴权再写一遍，从 SecurityUtils 取当前用户。
 */
@Service
public class AuthService {

    private final UserAccountRepository users;
    private final VisitorRepository visitors;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserAccountRepository users, VisitorRepository visitors,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.visitors = visitors;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResult login(String username, String password) {
        UserAccount user = users.findByUsername(username)
                .orElseThrow(() -> new BusinessException("用户名或密码错误"));
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new BusinessException("账号已停用");
        }
        return toResult(user);
    }

    @Transactional
    public LoginResult register(RegisterRequest request) {
        if (users.findByUsername(request.username()).isPresent()) {
            throw new BusinessException("用户名已存在");
        }
        UserAccount user = new UserAccount();
        user.setUsername(request.username());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.PATIENT);
        user.setRealName(request.realName().trim());
        user.setPhone(blankToNull(request.phone()));
        user.setSex(blankToNull(request.sex()));
        user.setAge(request.age());
        user.setStatus("ACTIVE");
        users.save(user);

        Visitor self = new Visitor();
        self.setUserId(user.getId());
        self.setName(user.getRealName());
        self.setRelationship("本人");
        self.setSex(user.getSex());
        self.setAge(user.getAge());
        self.setPhone(user.getPhone());
        self.setChronicFlag(false);
        visitors.save(self);
        return toResult(user);
    }

    @Transactional
    public Profile updateProfile(ProfileUpdate request) {
        AuthUser current = SecurityUtils.current();
        UserAccount user = users.findById(current.userId())
                .orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        user.setRealName(request.realName().trim());
        user.setPhone(blankToNull(request.phone()));
        user.setEmail(blankToNull(request.email()));
        user.setSex(blankToNull(request.sex()));
        user.setAge(request.age());
        user.setIdCard(blankToNull(request.idCard()));
        return toProfile(user);
    }

    public Profile me() {
        AuthUser current = SecurityUtils.current();
        UserAccount user = users.findById(current.userId())
                .orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        return toProfile(user);
    }

    private Profile toProfile(UserAccount user) {
        return new Profile(user.getId(), user.getUsername(), user.getRealName(), user.getRole().name(),
                user.getPhone(), user.getEmail(), user.getSex(), user.getAge(), user.getIdCard(), user.getStatus());
    }

    private LoginResult toResult(UserAccount user) {
        AuthUser authUser = new AuthUser(user.getId(), user.getUsername(), user.getRole().name(), user.getRealName());
        return new LoginResult(jwtService.issue(authUser), user.getId(), user.getUsername(),
                user.getRealName(), user.getRole().name());
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
