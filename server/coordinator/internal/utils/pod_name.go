package utils

import (
	"fmt"
	"github.com/google/uuid"
	"os"
)

const (
	PodName string = "POD_NAME"
)

func GetInstanceName() string {
	instanceName := os.Getenv(PodName)
	if instanceName == "" {
		instanceName = fmt.Sprintf("coordiantor-%s", uuid.New().String())
	}
	return instanceName
}
