package com.melih.biletio.identity.service;

import com.melih.biletio.identity.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class RecipientServiceImpl implements RecipientService {

    private static final Logger logger = LoggerFactory.getLogger(RecipientServiceImpl.class);

    private final UserAccountRepository userAccountRepository;

    RecipientServiceImpl(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public GetAnswer get(GetRequest request) {
        try {
            return userAccountRepository.findById(request.userId())
                    .map(account -> new GetAnswer(Status.SUCCESS, account.getEmail()))
                    .orElseGet(() -> new GetAnswer(Status.NOT_FOUND, null));
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new GetAnswer(Status.FAILURE, null);
        }
    }
}
