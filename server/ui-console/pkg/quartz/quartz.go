package quartz

import (
	"context"
	"github.com/reugn/go-quartz/quartz"
)

func InitScheduler() (quartz.Scheduler, error) {
	ctx := context.Background()

	s, err := quartz.NewStdScheduler()
	if err != nil {
		return nil, err
	}

	s.Start(ctx)
	return s, nil
}
