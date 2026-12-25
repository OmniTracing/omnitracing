package agent_collector

import (
	"testing"
)

func TestCheckYAMLSyntax(t *testing.T) {
	type args struct {
		input string
	}
	tests := []struct {
		name    string
		args    args
		wantErr bool
	}{
		{
			name: "t1",
			args: args{
				input: `policies:
  - name: probabilistic-policy-default
    type: probabilistic
    probabilistic:
      sampling_percentage: 0.2
  - name: rate-guarantee-route
    type: rate_guarantee
    rate_guarantee:
      interval: 600
  - name: trace-error-status-policy
    type: status_code
    status_code:
      status_codes:
        - ERROR
`,
			},
			wantErr: false,
		},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			if err := CheckYAMLSyntax(tt.args.input); (err != nil) != tt.wantErr {
				t.Errorf("CheckYAMLSyntax() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}
