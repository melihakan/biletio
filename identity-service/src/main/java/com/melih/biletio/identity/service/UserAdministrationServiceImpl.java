package com.melih.biletio.identity.service;

import java.util.Locale;

import com.melih.biletio.identity.entity.UserAccount;
import com.melih.biletio.identity.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
class UserAdministrationServiceImpl implements UserAdministrationService {

    private static final Logger logger = LoggerFactory.getLogger(UserAdministrationServiceImpl.class);

    private final UserAccountRepository userAccountRepository;

    UserAdministrationServiceImpl(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public GetAnswer get(GetRequest request) {
        try {
            return userAccountRepository.findById(request.userId())
                    .map(user -> new GetAnswer(Status.SUCCESS, toView(user)))
                    .orElseGet(() -> new GetAnswer(Status.NOT_FOUND, null));
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new GetAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public SearchAnswer search(SearchRequest request) {
        try {
            UserFilter filter = request.filter() == null ? new UserFilter(null, null) : request.filter();
            PagingContext paging = request.pagingContext() == null ? new PagingContext(0, 20) : request.pagingContext();
            String email = filter.email() == null ? "" : filter.email().strip().toLowerCase(Locale.ROOT);
            Page<UserView> users = userAccountRepository.searchUsers(
                            email, filter.role(), PageRequest.of(paging.page(), paging.size()))
                    .map(this::toView);
            return new SearchAnswer(
                    Status.SUCCESS, users.getContent(), users.getNumber(), users.getSize(), users.getTotalElements());
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new SearchAnswer(Status.FAILURE, null, null, null, null);
        }
    }

    private UserView toView(UserAccount user) {
        return new UserView(user.getId(), user.getEmail(), user.getRole());
    }
}
