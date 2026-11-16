package att.service.strategy;

import org.springframework.stereotype.Service;

import att.context.DataTimeContext;
import att.service.base.DataTimeServiceBase;

@Service
public class GetRecordsByRangeService extends DataTimeServiceBase<Void> {

    @Override
    public void preExecution(DataTimeContext<Void> context) {
    }

    @Override
    protected void fetch(DataTimeContext<Void> context) {
        context.setUserWorkSessionList(timeRepository.findByUserIdAndWorkDateBetween(context.getTenantId(),
                context.getIdUser(),
                context.getStartDate(), context.getEndDate()));

    }
}